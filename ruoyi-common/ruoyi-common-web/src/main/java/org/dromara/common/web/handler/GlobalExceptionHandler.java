package org.dromara.common.web.handler;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.http.HttpStatus;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.domain.R;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.exception.SseException;
import org.dromara.common.core.exception.base.BaseException;
import org.dromara.common.core.utils.SpringUtils;
import org.dromara.common.core.utils.StreamUtils;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.json.utils.JsonUtils;
import org.springframework.boot.json.JsonParseException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.expression.ExpressionException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.io.IOException;

/**
 * 全局异常处理器
 *
 * @author Lion Li
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * The public website API answers in English with a matching HTTP status; the admin API is unchanged
     */
    private static final String PUBLIC_API_PREFIX = "/api/v1/";

    private static boolean isPublicApi(HttpServletRequest request) {
        return StringUtils.startsWith(request.getRequestURI(), PUBLIC_API_PREFIX);
    }

    /**
     * 请求方式不支持
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public R<Void> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException e,
                                                       HttpServletRequest request, HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',不支持'{}'请求", requestURI, e.getMethod());
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_METHOD);
            return R.fail(HttpStatus.HTTP_BAD_METHOD, "Method " + e.getMethod() + " is not allowed for this endpoint.");
        }
        return R.fail(HttpStatus.HTTP_BAD_METHOD, e.getMessage());
    }

    /**
     * 业务异常
     */
    @ExceptionHandler(ServiceException.class)
    public R<Void> handleServiceException(ServiceException e, HttpServletRequest request, HttpServletResponse response) {
        log.error(e.getMessage());
        Integer code = e.getCode();
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, e.getMessage());
        }
        return ObjectUtil.isNotNull(code) ? R.fail(code, e.getMessage()) : R.fail(e.getMessage());
    }

    /**
     * 认证失败
     */
    @ResponseStatus(org.springframework.http.HttpStatus.UNAUTHORIZED)
    @ExceptionHandler(SseException.class)
    public String handleNotLoginException(SseException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        log.debug("请求地址'{}',认证失败'{}',无法访问系统资源", requestURI, e.getMessage());
        return JsonUtils.toJsonString(R.fail(HttpStatus.HTTP_UNAUTHORIZED, "认证失败，无法访问系统资源"));
    }

    /**
     * servlet异常
     */
    @ExceptionHandler(ServletException.class)
    public R<Void> handleServletException(ServletException e, HttpServletRequest request, HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}',发生未知异常.", requestURI, e);
        // e.g. a wrong content type (415) before any website API method was chosen
        if (isPublicApi(request) && e instanceof org.springframework.web.ErrorResponse errorResponse
            && errorResponse.getStatusCode().is4xxClientError()) {
            int status = errorResponse.getStatusCode().value();
            response.setStatus(status);
            String message = switch (status) {
                case HttpStatus.HTTP_UNSUPPORTED_TYPE -> "Unsupported content type. Please send JSON.";
                case HttpStatus.HTTP_NOT_ACCEPTABLE -> "The requested response format is not available.";
                case HttpStatus.HTTP_NOT_FOUND -> "Endpoint not found.";
                default -> "The request is not valid.";
            };
            return R.fail(status, message);
        }
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_INTERNAL_ERROR);
            return R.fail(HttpStatus.HTTP_INTERNAL_ERROR, "Something went wrong. Please try again.");
        }
        return R.fail("发生未知异常，请联系管理员");
    }

    /**
     * 业务异常
     */
    @ExceptionHandler(BaseException.class)
    public R<Void> handleBaseException(BaseException e, HttpServletRequest request, HttpServletResponse response) {
        log.error(e.getMessage());
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, e.getMessage());
        }
        return R.fail(e.getMessage());
    }

    /**
     * 请求路径中缺少必需的路径变量
     */
    @ExceptionHandler(MissingPathVariableException.class)
    public R<Void> handleMissingPathVariableException(MissingPathVariableException e, HttpServletRequest request, HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        log.error("请求路径中缺少必需的路径变量'{}',发生系统异常.", requestURI);
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, String.format("Missing required path parameter [%s].", e.getVariableName()));
        }
        return R.fail(String.format("请求路径中缺少必需的路径变量[%s]", e.getVariableName()));
    }

    /**
     * 请求参数类型不匹配
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public R<Void> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e, HttpServletRequest request, HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        log.error("请求参数类型不匹配'{}',发生系统异常.", requestURI);
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, String.format("Parameter [%s] must be of type '%s'.", e.getName(), e.getRequiredType() == null ? "unknown" : e.getRequiredType().getSimpleName()));
        }
        return R.fail(String.format("请求参数类型不匹配，参数[%s]要求类型为：'%s'，但输入值为：'%s'", e.getName(), e.getRequiredType().getName(), e.getValue()));
    }

    /**
     * 找不到路由
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public R<Void> handleNoHandlerFoundException(NoHandlerFoundException e, HttpServletRequest request,
                                                 HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}'不存在.", requestURI);
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_NOT_FOUND);
            return R.fail(HttpStatus.HTTP_NOT_FOUND, "Endpoint not found.");
        }
        return R.fail(HttpStatus.HTTP_NOT_FOUND, "请求地址不存在");
    }

    /**
     * 拦截未知的运行时异常
     */
    @ResponseStatus(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(IOException.class)
    public void handleIoException(IOException e, HttpServletRequest request) {
        String requestURI = request.getRequestURI();
        String path = SpringUtils.getProperty("message.path");
        if (requestURI.contains(path)) {
            // sse 经常性连接中断 例如关闭浏览器 直接屏蔽
            return;
        }
        log.error("请求地址'{}',连接中断", requestURI, e);
    }

    /**
     * sse 连接超时异常 不需要处理
     */
    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public void handleRuntimeException(AsyncRequestTimeoutException e) {
    }

    /**
     * 拦截未知的运行时异常
     */
    @ExceptionHandler(RuntimeException.class)
    public R<Void> handleRuntimeException(RuntimeException e, HttpServletRequest request, HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        String errorId = RandomUtil.randomNumbers(8);
        log.error("请求地址'{}',发生未知异常, 错误编号: {}", requestURI, errorId, e);
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_INTERNAL_ERROR);
            return R.fail(HttpStatus.HTTP_INTERNAL_ERROR, "Something went wrong. Please try again. [Error: " + errorId + "]");
        }
        // TEMPORARY diagnostic (admin outage, no server log access) - revert once the real cause is found
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return R.fail(requestURI + " :: " + root.getClass().getName() + ": " + root.getMessage() + " [错误编号: " + errorId + "]");
    }

    /**
     * 系统异常
     */
    @ExceptionHandler(Exception.class)
    public R<Void> handleException(Exception e, HttpServletRequest request, HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        String errorId = RandomUtil.randomNumbers(8);
        log.error("请求地址'{}',发生系统异常, 错误编号: {}", requestURI, errorId, e);
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_INTERNAL_ERROR);
            return R.fail(HttpStatus.HTTP_INTERNAL_ERROR, "Something went wrong. Please try again. [Error: " + errorId + "]");
        }
        return R.fail("发生系统异常，请联系管理员 [错误编号: " + errorId + "]");
    }

    /**
     * 自定义验证异常
     */
    @ExceptionHandler(BindException.class)
    public R<Void> handleBindException(BindException e, HttpServletRequest request, HttpServletResponse response) {
        log.error(e.getMessage());
        String message = StreamUtils.join(e.getAllErrors(), DefaultMessageSourceResolvable::getDefaultMessage, ", ");
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, message);
        }
        return R.fail(message);
    }

    /**
     * 自定义验证异常
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public R<Void> constraintViolationException(ConstraintViolationException e, HttpServletRequest request, HttpServletResponse response) {
        log.error(e.getMessage());
        String message = StreamUtils.join(e.getConstraintViolations(), ConstraintViolation::getMessage, ", ");
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, message);
        }
        return R.fail(message);
    }

    /**
     * 自定义验证异常
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e, HttpServletRequest request, HttpServletResponse response) {
        log.error(e.getMessage());
        String message = StreamUtils.join(e.getBindingResult().getAllErrors(), DefaultMessageSourceResolvable::getDefaultMessage, ", ");
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, message);
        }
        return R.fail(message);
    }

    /**
     * 方法参数校验异常 用于处理 @Validated 注解
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public R<Void> handlerMethodValidationException(HandlerMethodValidationException e, HttpServletRequest request, HttpServletResponse response) {
        log.error(e.getMessage());
        String message = StreamUtils.join(e.getAllErrors(), MessageSourceResolvable::getDefaultMessage, ", ");
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, message);
        }
        return R.fail(message);
    }

    /**
     * JSON 解析异常（Jackson 在处理 JSON 格式出错时抛出）
     * 可能是请求体格式非法，也可能是服务端反序列化失败
     */
    @ExceptionHandler(JsonParseException.class)
    public R<Void> handleJsonParseException(JsonParseException e, HttpServletRequest request, HttpServletResponse response) {
        String requestURI = request.getRequestURI();
        log.error("请求地址'{}' 发生 JSON 解析异常: {}", requestURI, e.getMessage());
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, "Request body is not valid JSON.");
        }
        return R.fail(HttpStatus.HTTP_BAD_REQUEST, "请求数据格式错误");
    }

    /**
     * 请求体读取异常（通常是请求参数格式非法、字段类型不匹配等）
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public R<Void> handleHttpMessageNotReadableException(HttpMessageNotReadableException e, HttpServletRequest request, HttpServletResponse response) {
        log.error("请求地址'{}', 参数解析失败: {}", request.getRequestURI(), e.getMessage());
        if (isPublicApi(request)) {
            response.setStatus(HttpStatus.HTTP_BAD_REQUEST);
            return R.fail(HttpStatus.HTTP_BAD_REQUEST, "Request data is malformed. Please check the fields you sent.");
        }
        return R.fail(HttpStatus.HTTP_BAD_REQUEST, "请求参数格式错误");
    }

    /**
     * SpEL 表达式相关异常
     */
    @ExceptionHandler(ExpressionException.class)
    public R<Void> handleSpelException(ExpressionException e, HttpServletRequest request) {
        log.error("请求地址'{}'，SpEL解析异常: {}", request.getRequestURI(), e.getMessage());
        return R.fail(HttpStatus.HTTP_INTERNAL_ERROR, "SpEL解析失败：" + e.getMessage());
    }

}
