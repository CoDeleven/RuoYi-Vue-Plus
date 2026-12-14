package org.dromara.system.api;

import org.dromara.system.api.domain.OssDTO;

import java.util.List;

/**
 * 通用 OSS服务
 *
 * @author Lion Li
 */
public interface OssService {

    /**
     * 通过ossId查询对应的url
     *
     * @param ossIds ossId串逗号分隔
     * @return url串逗号分隔
     */
    String selectUrlByIds(String ossIds);

    /**
     * 通过ossId查询对应的公开访问地址（固定、不过期的 HTTPS 链接），用于 Tour/Destination 等
     * 面向公开客户端展示的图片场景。
     * <p>
     * 仅当对应 OSS 配置的访问策略确实为私有（{@code AccessPolicy.PRIVATE}）时，才会回退为现有的
     * 预签名临时链接，以免在存储桶尚未切换为公开之前破坏现有功能。
     * </p>
     *
     * @param ossIds ossId串逗号分隔
     * @return url串逗号分隔
     */
    String selectPublicUrlByIds(String ossIds);

    /**
     * 通过ossId查询列表
     *
     * @param ossIds ossId串逗号分隔
     * @return 列表
     */
    List<OssDTO> selectByIds(String ossIds);
}
