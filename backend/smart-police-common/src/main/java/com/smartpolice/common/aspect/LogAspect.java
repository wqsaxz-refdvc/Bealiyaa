package com.smartpolice.common.aspect;

import com.smartpolice.common.annotation.Log;
import com.smartpolice.common.domain.OperLogEvent;
import com.smartpolice.common.domain.OperLogCollector;
import com.smartpolice.common.security.LoginUser;
import com.smartpolice.common.security.SecurityUtils;
import com.smartpolice.common.util.JsonUtils;
import com.smartpolice.common.util.MaskUtils;
import com.smartpolice.common.util.ServletUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 操作审计切面。
 * <p>采集调用信息后投递给 {@link OperLogCollector} 异步落库，不阻塞业务线程；
 * 请求参数中的手机号、身份证号在落库前做掩码处理。</p>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class LogAspect {

    private static final int MAX_TEXT_LENGTH = 2000;

    private final ObjectProvider<OperLogCollector> collectorProvider;

    // 绑定表达式里的名字必须与方法形参名一致（logAnnotation），否则 Spring 无法完成参数绑定，切面不会生效
    @Around("@annotation(logAnnotation)")
    public Object around(ProceedingJoinPoint joinPoint, Log logAnnotation) throws Throwable {
        long begin = System.currentTimeMillis();
        Object result = null;
        Throwable error = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable throwable) {
            error = throwable;
            throw throwable;
        } finally {
            record(joinPoint, logAnnotation, result, error, System.currentTimeMillis() - begin);
        }
    }

    private void record(ProceedingJoinPoint joinPoint, Log logAnnotation, Object result, Throwable error, long cost) {
        try {
            OperLogEvent event = new OperLogEvent();
            event.setModule(logAnnotation.title());
            event.setBusinessType(logAnnotation.businessType().name());
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            event.setMethod(joinPoint.getTarget().getClass().getSimpleName() + "." + signature.getName() + "()");

            HttpServletRequest request = ServletUtils.getRequest();
            event.setRequestMethod(request == null ? null : request.getMethod());
            event.setOperIp(ServletUtils.getClientIp(request));

            LoginUser user = SecurityUtils.getLoginUser();
            if (user != null) {
                event.setOperatorId(user.getUserId());
                event.setOperatorName(user.getUsername());
                event.setDeptName(user.getDeptName());
            }
            if (logAnnotation.saveParam()) {
                event.setOperParam(truncate(MaskUtils.maskSensitiveText(buildParams(joinPoint, signature))));
            }
            if (logAnnotation.saveResult() && result != null) {
                event.setJsonResult(truncate(MaskUtils.maskSensitiveText(JsonUtils.toJson(result))));
            }
            event.setStatus(error == null ? "0" : "1");
            if (error != null) {
                // 异常消息可能包含入参片段（请求体、证件号、手机号），落审计前统一脱敏
                event.setErrorMsg(truncate(MaskUtils.maskSensitiveText(error.getMessage())));
            }
            event.setCostTime(cost);
            event.setOperTime(LocalDateTime.now());

            collectorProvider.ifAvailable(collector -> collector.collect(event));
        } catch (Exception e) {
            // 审计失败不能影响业务；异常消息同样先脱敏再写日志
            log.error("记录操作日志失败: {}", MaskUtils.maskSensitiveText(e.getMessage()));
        }
    }

    private String buildParams(ProceedingJoinPoint joinPoint, MethodSignature signature) {
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0) {
            return null;
        }
        String[] names = signature.getParameterNames();
        Map<String, Object> params = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (isSkipped(arg)) {
                continue;
            }
            params.put(names != null && i < names.length ? names[i] : "arg" + i, arg);
        }
        return params.isEmpty() ? null : JsonUtils.toJson(params);
    }

    private boolean isSkipped(Object arg) {
        return arg instanceof HttpServletRequest
                || arg instanceof HttpServletResponse
                || arg instanceof MultipartFile
                || arg instanceof BindingResult;
    }

    private String truncate(String text) {
        if (text == null) {
            return null;
        }
        return text.length() <= MAX_TEXT_LENGTH ? text : text.substring(0, MAX_TEXT_LENGTH) + "...(truncated)";
    }
}
