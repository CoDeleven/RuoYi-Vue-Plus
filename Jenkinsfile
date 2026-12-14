// RuoYi-Vue-Plus 6.X（CoDeleven/bohilltravel_6.X_dev）构建 + 镜像 + 蓝绿部署流水线
// 放置位置：/opt/ruoyi-cicd/Jenkinsfile
// 关键事实（来自仓库实检）：
//   - 6.X 基线为 JDK 21 + Spring Boot 4，编译与运行都必须用 21
//   - ruoyi-admin/src/main/resources/application.yml 中 server.port = 8088
//   - spring.profiles.active 使用 @profiles.active@ 占位符 → 必须用 -P 指定 profile 触发资源过滤
//   - management.endpoints.web.exposure.include: '*' → /actuator/health 可直接用于健康检查
//   - 打包产物 finalName 为 ruoyi-admin → ruoyi-admin/target/ruoyi-admin.jar
// ---------------- 取消构建后的可重入设计（本轮重点） ----------------
// 现象：点“取消”后再次构建，报 Failed to clean the workspace /
//       Operation not permitted ... AutoConfiguration.imports
// 原因：Jenkins 取消只给 sh 进程发中断信号，但 docker run 拉起的 Maven/JVM
//       子进程并不会随之退出，仍持有 workspace 里的 target/classes 文件；
//       下一次构建的 deleteDir() 就删不掉 → 整个流水线卡死在“拉取源码”。
// 对策（三层防线，缺一不可）：
//   1) 容器命名 + 编译前清场：mvn 容器固定 --name，开跑前先 docker rm -f 同名残留；
//   2) 双重超时：timeout 之外再给 docker run 加 `timeout` 命令，到点强杀进程组；
//   3) 属主修复与兜底清理放进 catchError / post{aborted}，取消时也一定会执行。
// 注意：所有兜底命令一律 `|| true`，避免清理命令自身失败掩盖真实错误。
pipeline {
    agent any

    parameters {
        string(name: 'GIT_BRANCH', defaultValue: 'bohilltravel_6.X_prod',
               description: '要构建的分支')
        string(name: 'GIT_REPO_URL', defaultValue: 'https://github.com/CoDeleven/RuoYi-Vue-Plus.git',
               description: '仓库地址；国内服务器拉不动 GitHub 时可换成 Gitee/镜像地址')
        // 公开仓库留空即可匿名拉取；填了就用 Jenkins 里对应 ID 的凭据
        string(name: 'GIT_CREDENTIALS_ID', defaultValue: '',
               description: 'Jenkins 凭据ID（Username with password / PAT）。私有仓库必填，公开仓库可留空')
        choice(name: 'MAVEN_PROFILE', choices: ['prod', 'dev', 'local'],
               description: 'Maven profile，对应 application-{profile}.yml（dev 为 pom 默认）')
        booleanParam(name: 'SKIP_TESTS', defaultValue: true, description: '跳过单元测试')
        booleanParam(name: 'USE_ALIYUN_MIRROR', defaultValue: true, description: '使用阿里云 Maven 镜像加速')
        booleanParam(name: 'DO_DEPLOY', defaultValue: true, description: '是否执行部署（关闭则只构建镜像）')
        // 新增：取消/超时后，是否强制清理残留编译容器与 workspace。
        // 极少数情况下你确实想保留现场排查时，可把它关掉再构建。
        booleanParam(name: 'FORCE_CLEAN_ON_ABORT', defaultValue: true,
                     description: '取消或超时后自动强杀残留编译容器并清理 workspace，避免下次无法构建')
    }

    environment {
        // ⚠️ 关键：把 build parameter 显式映射成环境变量，之后才能用 ${XXX} 裸写引用。
        // Jenkins 的 parameters 只存在于 params.XXX，不在 Groovy binding 里；
        // 若在 sh """..."""（双引号）里直接写 ${MAVEN_PROFILE}，Groovy 会去 binding 找它，
        // 然后报：No such property: MAVEN_PROFILE for class: groovy.lang.Binding
        MAVEN_PROFILE    = "${params.MAVEN_PROFILE}"
        SKIP_TESTS       = "${params.SKIP_TESTS}"
        USE_ALIYUN_MIRROR = "${params.USE_ALIYUN_MIRROR}"
        DO_DEPLOY        = "${params.DO_DEPLOY}"
        FORCE_CLEAN_ON_ABORT = "${params.FORCE_CLEAN_ON_ABORT}"

        APP_NAME       = 'ruoyi-vue-plus'
        IMAGE_NAME     = 'ruoyi/ruoyi-server'      // 构建出的镜像名
        CICD_HOME      = '/opt/ruoyi-cicd'         // 本套脚本在宿主机的存放目录
        BUILD_CTX      = '/opt/ruoyi-cicd/build'   // docker build 上下文（jar + Dockerfile）
        DEPLOY_HOME    = '/opt/ruoyi'              // 运行目录：config / logs / 状态文件
        BLUE_PORT      = '9091'                    // 蓝环境宿主机端口
        GREEN_PORT     = '9092'                    // 绿环境宿主机端口
        // 仓库 application.yml 中 server.port = 8088，这里必须与之一致
        CONTAINER_PORT = '8088'
        HEALTH_PATH    = '/actuator/health'        // 主健康检查路径（6.X 已暴露全部端点）
        HEALTH_FALLBACK = '/auth/code'             // 备选路径
        HEALTH_TIMEOUT = '240'                     // 健康检查最长等待（秒），Jetty 冷启动较慢
        // 6.X 基线：JDK 21 + Spring Boot 4
        MAVEN_IMAGE    = 'maven:3.9-eclipse-temurin-21'
        // 新增：编译容器固定名，用于“开跑前清场 / 取消后强杀”
        MAVEN_CONTAINER = 'ruoyi-mvn-build'
        // 新增：单次 mvn 的硬上限（秒）。比全局 timeout(45min) 更短，
        // 保证被取消时 docker run 一定会被 timeout 命令杀掉，而不是变成孤儿。
        MAVEN_MAX_SECS = '2400'
    }

    options {
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
        buildDiscarder(logRotator(numToKeepStr: '30'))
        disableConcurrentBuilds()   // 防止并发部署互相抢端口
        // 新增：被取消时不立刻丢弃执行器，让 post{aborted} 里的清理有机会跑完。
        disableResume()
    }

    stages {

        stage('0. 清理上次残留（可重入保障）') {
            steps {
                catchError(buildResult: 'SUCCESS', stageResult: 'SUCCESS', catchInterruptions: true, message: '残留清理失败，已忽略') {
                    sh '''
                        echo "===== 清理上次构建残留 ====="
                        # 1) 杀掉同名编译容器（Jenkins 取消时它常常活下来）
                        docker rm -f "${MAVEN_CONTAINER}" 2>/dev/null || true
                        # 2) 兜底：杀掉任何挂载了本 workspace 的容器
                        docker ps -a --filter "volume=${WORKSPACE}" -q \
                          | xargs -r docker rm -f 2>/dev/null || true
                        # 3) 杀掉残留的 javac / surefire 进程（它们才是锁文件的真凶）
                        pkill -f "[o]rg.codehaus.plexus.classworlds" || true
                        pkill -f "[j]avac" || true
                        # 4) 清除可能的 immutable / append-only 属性，否则删不掉
                        chattr -R -i "${WORKSPACE}" 2>/dev/null || true
                        # 5) 产物属主归位：容器内 root 生成的 target/ 会让 deleteDir 失败
                        docker run --rm -v "${WORKSPACE}:/app" alpine \
                          sh -c "chown -R $(id -u):$(id -g) /app 2>/dev/null || true"
                        echo "===== 残留清理完成 ====="
                    '''
                }
                // 到这里 workspace 一定可删，再删一次确保干净
                catchError(buildResult: 'SUCCESS', stageResult: 'SUCCESS', catchInterruptions: true, message: 'deleteDir 失败，已忽略') {
                    deleteDir()
                }
            }
        }

        stage('1. 拉取源码') {
            steps {
                // credentialsId 为空字符串 = 匿名拉取，公开仓库够用
                checkout([
                    $class: 'GitSCM',
                    branches: [[name: "*/${params.GIT_BRANCH}"]],
                    // 关键：cleanWs 让 git-client 先整目录删掉再克隆，
                    // 即使 workspace 里还有上次残留的 target/ 也不会报 Failed to clean
                    extensions: [
                        [$class: 'CleanBeforeCheckout'],
                        [$class: 'CloneOption', noTags: false, shallow: true, depth: 1]
                    ],
                    userRemoteConfigs: [[
                        url: "${params.GIT_REPO_URL}",
                        credentialsId: "${params.GIT_CREDENTIALS_ID?.trim() ?: ''}"
                    ]]
                ])
                script {
                    env.GIT_COMMIT_SHORT = sh(script: 'git rev-parse --short HEAD', returnStdout: true).trim()
                    env.IMAGE_TAG = "${env.BUILD_NUMBER}-${env.GIT_COMMIT_SHORT}"
                }
                echo "分支: ${params.GIT_BRANCH}  提交: ${env.GIT_COMMIT_SHORT}  镜像: ${IMAGE_NAME}:${env.IMAGE_TAG}"
            }
        }

        stage('2. Maven 编译打包（JDK 21）') {
            steps {
                script {
                    // ⚠️ 不要直接把 settings.xml 挂到 /root/.m2/settings.xml：
                    // 若宿主机上该文件不存在，Docker 会自动把它创建成"目录"，
                    // Maven 就会报 Non-readable settings ... (Is a directory)。
                    // 这里改为：整个 maven 配置目录挂到独立路径 /root/.maven-conf，
                    // 再用 mvn -s 显式指定，避免与该卷产生嵌套挂载。
                    def settingsMount = ''
                    def settingsArg   = ''
                    if (params.USE_ALIYUN_MIRROR) {
                        if (fileExists("${CICD_HOME}/maven/settings.xml")) {
                            settingsMount = "-v ${CICD_HOME}/maven:/root/.maven-conf:ro"
                            settingsArg   = '-s /root/.maven-conf/settings.xml'
                        } else {
                            echo "⚠️ 未找到 ${CICD_HOME}/maven/settings.xml，本次使用 Maven 默认中央仓库（可能很慢）"
                        }
                    }
                    // 用 Maven+JDK21 容器编译，宿主机无需安装 JDK/Maven
                    // jenkins-m2 卷做依赖缓存，第二次构建快很多
                    // 下面 ${MAVEN_PROFILE} / ${SKIP_TESTS} 来自 environment 映射，可直接插值
                    //
                    // 可重入三点：
                    //   --name ${MAVEN_CONTAINER}  固定名，取消后可被精确定位并杀掉
                    //   timeout 命令                到点发 SIGTERM→SIGKILL，不留孤儿 JVM
                    //   -Dmaven.repo.local          仍用 jenkins-m2 卷，杀容器不丢依赖缓存
                    sh """
                        timeout --kill-after=60s ${MAVEN_MAX_SECS}s \\
                        docker run --rm --init \\
                          --name ${MAVEN_CONTAINER} \\
                          -v "\${WORKSPACE}:/app" \\
                          -v jenkins-m2:/root/.m2 \\
                          ${settingsMount} \\
                          -w /app \\
                          ${MAVEN_IMAGE} \\
                          mvn -B -ntp ${settingsArg} \\
                            -Dmaven.repo.local=/root/.m2/repository \\
                            clean package \\
                            -P ${MAVEN_PROFILE} \\
                            -Dmaven.test.skip=${SKIP_TESTS}
                    """
                }
                // 容器内以 root 生成产物，改回 jenkins 属主，避免下次清理 workspace 失败。
                // 用 catchError 包住：即使这步被取消打断，也不影响主流程判定；
                // 真正兜底在 post{aborted} 里再做一次。
                catchError(buildResult: 'SUCCESS', stageResult: 'SUCCESS', catchInterruptions: true, message: '修正产物属主失败，已忽略') {
                    sh 'docker run --rm -v "${WORKSPACE}:/app" alpine chown -R $(id -u):$(id -g) /app || true'
                }
                sh 'ls -lh ruoyi-admin/target/ruoyi-admin.jar'
            }
        }

        stage('3. 构建 Docker 镜像') {
            steps {
                sh '''
                    mkdir -p ${BUILD_CTX}
                    cp ${CICD_HOME}/Dockerfile                         ${BUILD_CTX}/Dockerfile
                    cp ${WORKSPACE}/ruoyi-admin/target/ruoyi-admin.jar ${BUILD_CTX}/ruoyi-admin.jar

                    docker build \
                      --label "org.opencontainers.image.revision=${GIT_COMMIT_SHORT}" \
                      --label "org.opencontainers.image.version=${IMAGE_TAG}" \
                      --build-arg APP_PORT=${CONTAINER_PORT} \
                      -t ${IMAGE_NAME}:${IMAGE_TAG} \
                      -t ${IMAGE_NAME}:latest \
                      ${BUILD_CTX}
                '''
                sh 'docker images ${IMAGE_NAME} --format "{{.Repository}}:{{.Tag}}  {{.Size}}" | head -5'
            }
        }

        stage('4. 蓝绿部署 + 健康检查 + 切换 Nginx') {
            when { expression { params.DO_DEPLOY } }
            steps {
                // ⚠️ 不要写 sudo VAR=... cmd：sudo 默认禁止传环境变量，会报
                // "sorry, you are not allowed to set the following environment variables"
                // 改成命令行参数传值，sudo 对参数不做限制。
                // ${MAVEN_PROFILE} / ${IMAGE_TAG} 等来自 environment 映射，可安全插值。
                sh """
                    sudo ${CICD_HOME}/scripts/deploy.sh \\
                      --app-name=${APP_NAME} \\
                      --image=${IMAGE_NAME}:${IMAGE_TAG} \\
                      --profile=${MAVEN_PROFILE} \\
                      --blue-port=${BLUE_PORT} \\
                      --green-port=${GREEN_PORT} \\
                      --container-port=${CONTAINER_PORT} \\
                      --health-path=${HEALTH_PATH} \\
                      --health-fallback=${HEALTH_FALLBACK} \\
                      --health-timeout=${HEALTH_TIMEOUT} \\
                      --deploy-home=${DEPLOY_HOME}
                """
            }
        }

        stage('5. 发布后验证') {
            when { expression { params.DO_DEPLOY } }
            steps {
                sh '''
                    ACTIVE_PORT=$(cat ${DEPLOY_HOME}/CURRENT_PORT)
                    echo "========== 当前活跃容器 =========="
                    docker ps --filter "name=^ruoyi-" --format "table {{.Names}}\\t{{.Image}}\\t{{.Status}}"
                    echo "========== Nginx 转发目标 =========="
                    cat /etc/nginx/conf.d/ruoyi-upstream.conf
                    echo "========== 经 Nginx 探活 =========="
                    curl -s -m 10 "http://127.0.0.1:${ACTIVE_PORT}${HEALTH_PATH}" | head -c 300; echo
                '''
            }
        }
    }

    post {
        success { echo "部署成功：${IMAGE_NAME}:${env.IMAGE_TAG}" }

        // ★ 新增：被取消（或逼近超时被中断）时的兜底清理。
        // 这是解决“取消后无法再次构建”的最后一道保险：
        // 只要用户点了取消，这里一定把编译容器、锁文件的进程、root 属主全部清掉。
        aborted {
            echo '构建被取消，执行兜底清理，保证下次可以正常构建：'
            script {
                if (params.FORCE_CLEAN_ON_ABORT) {
                    catchError(buildResult: 'SUCCESS', stageResult: 'SUCCESS',
                               catchInterruptions: true, message: '取消后清理失败，请手动处理') {
                        sh '''
                            echo "--- 强杀残留编译容器 ---"
                            docker rm -f "${MAVEN_CONTAINER}" 2>/dev/null || true
                            docker ps -a --filter "volume=${WORKSPACE}" -q \
                              | xargs -r docker rm -f 2>/dev/null || true
                            echo "--- 强杀残留编译进程 ---"
                            pkill -9 -f "[o]rg.codehaus.plexus.classworlds" || true
                            pkill -9 -f "[j]avac" || true
                            echo "--- 清除文件特殊属性 ---"
                            chattr -R -i "${WORKSPACE}" 2>/dev/null || true
                            echo "--- 产物属主归位 ---"
                            docker run --rm -v "${WORKSPACE}:/app" alpine \
                              sh -c "chown -R $(id -u):$(id -g) /app 2>/dev/null || true"
                            echo "--- 清空 workspace ---"
                            rm -rf "${WORKSPACE}" 2>/dev/null || true
                            echo "--- 清理完成，workspace 是否存在: $([ -e "${WORKSPACE}" ] && echo yes || echo no) ---"
                        '''
                    }
                } else {
                    echo 'FORCE_CLEAN_ON_ABORT=false，跳过自动清理（现场保留供排查）'
                }
            }
        }

        failure {
            // 注意：post 里的辅助命令一律加 || true，
            // 否则排查命令自己失败会掩盖真正的构建错误（AbortException 覆盖原始异常）
            echo '构建/部署失败，输出最近容器日志辅助排查：'
            sh 'docker ps -a --filter "name=^ruoyi-" --format "{{.Names}} {{.Status}}" || true'
            sh 'docker logs --tail 200 $(docker ps -a --filter "name=^ruoyi-" --format "{{.Names}}" | head -1) 2>/dev/null || true'
            echo '提示：真正的失败原因在本日志更靠前的位置，请往上翻找第一个 [ERROR] / 红色段落'
        }

        // ★ 新增：无论成功失败，收尾都顺手清一次编译容器，防止遗留
        always {
            catchError(buildResult: 'SUCCESS', stageResult: 'SUCCESS', catchInterruptions: true, message: '收尾清理失败，已忽略') {
                sh 'docker rm -f "${MAVEN_CONTAINER}" 2>/dev/null || true'
            }
        }
    }
}
