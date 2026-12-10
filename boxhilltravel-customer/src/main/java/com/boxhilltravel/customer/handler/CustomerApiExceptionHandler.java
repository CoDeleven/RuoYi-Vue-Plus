package com.boxhilltravel.customer.handler;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenException;
import com.baomidou.lock.exception.LockFailureException;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.domain.R;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.exception.base.BaseException;
import org.dromara.common.core.utils.StreamUtils;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

/**
 * Errors from the public website API (/api/v1/**): plain English messages and an HTTP status that
 * matches the problem. Internal details only go to the server log, referenced by the error id.
 * The admin API keeps using the shared GlobalExceptionHandler.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.boxhilltravel.customer.controller")
public class CustomerApiExceptionHandler {

    private static final String GENERIC_ERROR = "Something went wrong. Please try again.";

    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<R<Void>> handleServiceException(ServiceException e, HttpServletRequest request) {
        Integer code = e.getCode();
        HttpStatus status = ObjectUtil.isNotNull(code) && HttpStatus.resolve(code) != null
            ? HttpStatus.valueOf(code)
            : HttpStatus.BAD_REQUEST;
        // Server-side failures can carry internal text, so the visitor only gets the generic message
        if (status.is5xxServerError()) {
            return internalError(e, request);
        }
        return fail(status, e.getMessage());
    }

    /** Known business errors with a translated message, e.g. a blocked account or a failed sign-up */
    @ExceptionHandler(BaseException.class)
    public ResponseEntity<R<Void>> handleBaseException(BaseException e) {
        return fail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<R<Void>> handleDuplicateKey(DuplicateKeyException e, HttpServletRequest request) {
        log.warn("Duplicate record on '{}': {}", request.getRequestURI(), e.getMessage());
        return fail(HttpStatus.CONFLICT, "This record already exists.");
    }

    @ExceptionHandler(LockFailureException.class)
    public ResponseEntity<R<Void>> handleLockFailure(LockFailureException e) {
        return fail(HttpStatus.SERVICE_UNAVAILABLE, "We're still processing your previous request. Please try again in a moment.");
    }

    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<R<Void>> handleNotLogin(NotLoginException e) {
        return fail(HttpStatus.UNAUTHORIZED, "Please sign in to continue.");
    }

    @ExceptionHandler({NotPermissionException.class, NotRoleException.class})
    public ResponseEntity<R<Void>> handleForbidden(RuntimeException e) {
        return fail(HttpStatus.FORBIDDEN, "You don't have access to this.");
    }

    /** Any other sign-in problem (expired or invalid session, disabled account) */
    @ExceptionHandler(SaTokenException.class)
    public ResponseEntity<R<Void>> handleSaToken(SaTokenException e) {
        return fail(HttpStatus.UNAUTHORIZED, "Please sign in to continue.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<R<Void>> handleUnreadableBody(HttpMessageNotReadableException e, HttpServletRequest request) {
        log.warn("Unreadable request body for '{}': {}", request.getRequestURI(), e.getMessage());
        return fail(HttpStatus.BAD_REQUEST, "The request body is missing or is not valid JSON.");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<R<Void>> handleMissingParameter(MissingServletRequestParameterException e) {
        return fail(HttpStatus.BAD_REQUEST, "Missing required parameter: " + e.getParameterName() + ".");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<R<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return fail(HttpStatus.BAD_REQUEST, "Invalid value for parameter: " + e.getName() + ".");
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<R<Void>> handleBindException(BindException e) {
        String message = StreamUtils.join(e.getAllErrors(), DefaultMessageSourceResolvable::getDefaultMessage, ", ");
        return fail(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<R<Void>> handleConstraintViolation(ConstraintViolationException e) {
        String message = StreamUtils.join(e.getConstraintViolations(), ConstraintViolation::getMessage, ", ");
        return fail(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<R<Void>> handleMethodValidation(HandlerMethodValidationException e) {
        String message = e.getAllErrors().stream()
            .map(MessageSourceResolvable::getDefaultMessage)
            .collect(Collectors.joining(", "));
        return fail(HttpStatus.BAD_REQUEST, message);
    }

    /** Request problems Spring reports with its own status, e.g. wrong content type (415) or a missing header */
    @ExceptionHandler(ServletException.class)
    public ResponseEntity<R<Void>> handleServletException(ServletException e, HttpServletRequest request) {
        HttpStatus status = e instanceof ErrorResponse errorResponse
            ? HttpStatus.resolve(errorResponse.getStatusCode().value())
            : null;
        if (status == null || status.is5xxServerError()) {
            return internalError(e, request);
        }
        return fail(status, clientErrorMessage(status));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<R<Void>> handleUnexpected(Exception e, HttpServletRequest request) {
        return internalError(e, request);
    }

    /** English message for a request-level error on the public API */
    private static String clientErrorMessage(HttpStatus status) {
        return switch (status) {
            case UNSUPPORTED_MEDIA_TYPE -> "Unsupported content type. Please send JSON.";
            case NOT_ACCEPTABLE -> "The requested response format is not available.";
            case METHOD_NOT_ALLOWED -> "This method is not allowed for this endpoint.";
            case NOT_FOUND -> "Endpoint not found.";
            default -> "The request is not valid.";
        };
    }

    private static ResponseEntity<R<Void>> internalError(Exception e, HttpServletRequest request) {
        String errorId = IdUtil.fastSimpleUUID();
        log.error("Unexpected error on '{}', error id: {}", request.getRequestURI(), errorId, e);
        return fail(HttpStatus.INTERNAL_SERVER_ERROR, GENERIC_ERROR + " [Error ID: " + errorId + "]");
    }

    private static ResponseEntity<R<Void>> fail(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(R.fail(status.value(), message));
    }
}
