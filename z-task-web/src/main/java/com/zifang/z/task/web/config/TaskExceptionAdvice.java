package com.zifang.z.task.web.config;

import com.zifang.util.core.meta.Result;
import com.zifang.util.core.meta.ResultCode;
import com.zifang.z.task.core.common.exception.BusinessException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * z-task 业务异常的面：把 {@link BusinessException} 的原始提示透传给前端。
 *
 * <p>宿主（aio 内嵌）有别的板块全局兜底 ExceptionHandler，会压成
 * 「处理失败|服务器内部错误: BusinessException」——流转闸门的
 * REQ_REJECT 提示（票号/审批人）必须原样到达用户，故以最高优先级截获。</p>
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class TaskExceptionAdvice {

    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException ex) {
        return Result.<Void>fail(ex.getMessage()).code(ex.getCode() == null
                ? ResultCode.PARAM_VALID_ERROR.getCode() : ex.getCode());
    }
}
