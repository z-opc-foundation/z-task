package com.zifang.z.task.web.api.request;

import java.time.LocalDate;

/**
 * 任务创建/更新请求体.
 * <p>
 * 字段契约与前端 TaskEdit.jsx 表单对齐 (title/status/priority/projectId/listId/dueDate/description)。
 */
public class TaskReq {
    private String title;
    private String description;
    private Long projectId;
    private Long boardId;
    private Long listId;
    private Integer priority;
    private Integer status;
    private LocalDate dueDate;
    /** 父任务ID（NULL=顶层；大 task ↔ 产品级 task 父子） */
    private Long parentTaskId;
    /** 产品编码（绑定 z-product；NULL=非产品级） */
    private String productCode;
    /** 全链路阶段: DESIGN|DEV|AI_DELIVERY|RELEASE|TEST */
    private String phase;

    public Long getParentTaskId() {
        return parentTaskId;
    }

    public void setParentTaskId(Long parentTaskId) {
        this.parentTaskId = parentTaskId;
    }

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public String getPhase() {
        return phase;
    }

    public void setPhase(String phase) {
        this.phase = phase;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public Long getBoardId() {
        return boardId;
    }

    public void setBoardId(Long boardId) {
        this.boardId = boardId;
    }

    public Long getListId() {
        return listId;
    }

    public void setListId(Long listId) {
        this.listId = listId;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }
}
