package com.zifang.z.task.core.integration.notify;

import com.zifang.z.task.core.domain.entity.Task;

/**
 * 任务事件通知的能力接缝 (SPI, 宿主实现) — z-script 的 ScriptMessageSender 同范式.
 *
 * <p>板块只声明「发生了什么」(谁被分派了哪个任务), 消息投递由宿主实现:
 * z-opc 用 z-msg-client 打消息中心 (AK 配宿主环境变量, 不进板块代码/日志);
 * standalone z-task-admin 未装配实现时安静跳过, 不影响任务主链路。
 */
public interface TaskNotifier {

    /** 能力是否就绪 (宿主配没配 z-msg 凭据) */
    boolean isAvailable();

    /** 不可用时的原因 (人话); isAvailable() 为 true 时返回 null */
    default String unavailableReason() {
        return null;
    }

    /**
     * 任务被分派给某人.
     *
     * @param task            任务 (含 title/productCode/phase)
     * @param assigneeUserId  被分派人 userId
     * @param projectName     任务所属项目名 (可空)
     */
    void notifyTaskAssigned(Task task, String assigneeUserId, String projectName);
}
