package com.zifang.z.task.core.integration.approval;

/**
 * 发布审批闸门 SPI（msg SPI 同款宿主装配模式）。
 *
 * <p>z-task 在任务进入 RELEASE 阶段时经本闸门开 ctc 审批票、查票放行；
 * 宿主（aio 内嵌 z-ctc 时）提供实现，standalone z-task-admin 无实现时
 * 流转行为不变（不闸）。失败永不阻断主流程之外的语义由实现方保证：
 * 本 SPI 的异常会被 updateTaskPhase 转 REQ_REJECT 业务提示。</p>
 */
public interface TaskApprovalGate {

    String DECISION_APPROVED = "APPROVED";
    String DECISION_PENDING = "PENDING";
    String DECISION_REJECTED = "REJECTED";

    /** 宿主是否装配好闸门（缺 AK 凭据/远端不可达时 false，z-task 静默跳过）。 */
    boolean isAvailable();

    /**
     * 开发布审批票。
     *
     * @return 票引用（ctc 侧 UUID id + 展示编码 AP...）
     */
    TicketRef requestReleaseApproval(Long taskId, String taskTitle, String productCode, String applicantId);

    /** 按票 UUID 查裁决。 */
    TicketVerdict checkReleaseApproval(String ticketId);

    /** 票引用。 */
    record TicketRef(String ticketId, String ticketCode) {
    }

    /** 票裁决（decision 见 DECISION_* 常量）。 */
    record TicketVerdict(String decision, String ticketCode, String message) {
    }
}
