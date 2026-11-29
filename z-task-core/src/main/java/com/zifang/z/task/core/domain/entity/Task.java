package com.zifang.z.task.core.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.zifang.z.meta.api.annotation.BizField;
import com.zifang.z.meta.api.annotation.BizModel;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 任务表
 * <p>
 * 权威 schema 见 _doc/002_deploy/init/schema.sql (z_task_task)。
 *
 * @author zifang
 * @TableField mappings bridge the entity (new design) to the actual
 * DB columns (old design) without touching the DB.
 */
@BizModel(name = "任务表", module = "z-task", description = "任务表 权威 schema 见 _doc/002_deploy/init/schema.sql (z_task_task)。 DB columns (old design) without touching the DB.")
@TableName("z_task_task")
public class Task implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 全链路阶段（2026-11-29 CEO 全链路机制）：
     * task 与产品设计/开发/AI 交付/发版/测试的阶段流转对齐。
     */
    public static final String PHASE_DESIGN = "DESIGN";
    public static final String PHASE_DEV = "DEV";
    public static final String PHASE_AI_DELIVERY = "AI_DELIVERY";
    public static final String PHASE_RELEASE = "RELEASE";
    public static final String PHASE_TEST = "TEST";

    public static final java.util.List<String> PHASES = java.util.Arrays.asList(
            PHASE_DESIGN, PHASE_DEV, PHASE_AI_DELIVERY, PHASE_RELEASE, PHASE_TEST);

    /**
     * 父任务ID（NULL=顶层）。大 task ↔ 产品级 task 的父子关系：
     * 工作空间里的大 task 是顶层，挂到具体产品的子 task 一层。
     */
    @TableField("parent_task_id")
    @BizField(name = "父任务ID", type = BizField.FieldType.INTEGER)
    private Long parentTaskId;

    /**
     * 产品编码（绑定 z-product 的产品；NULL=非产品级任务）。
     * 一个大 task 干完会扇出多个产品的变更 ⇒ 产品视角按此列反查。
     */
    @TableField("product_code")
    @BizField(name = "产品编码", type = BizField.FieldType.STRING)
    private String productCode;

    /**
     * 全链路阶段: DESIGN|DEV|AI_DELIVERY|RELEASE|TEST（NULL=未进入链路）。
     */
    @TableField("phase")
    @BizField(name = "全链路阶段", type = BizField.FieldType.STRING)
    private String phase;

    /**
     * 发布审批票 UUID（ctc 审批引擎; 非空=RELEASE 待审/在审; 批准后清空放行）。
     */
    @TableField("release_ticket_id")
    @BizField(name = "发布审批票ID", type = BizField.FieldType.STRING)
    private String releaseTicketId;

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    @BizField(name = "主键ID", type = BizField.FieldType.INTEGER)
    private Long id;

    /**
     * 任务标题
     * <p>DB column is `name`.
     */
    @TableField("name")
    @BizField(name = "任务标题", type = BizField.FieldType.STRING)
    private String title;

    /**
     * 任务描述(Markdown)
     */
    @BizField(name = "任务描述(Markdown)", type = BizField.FieldType.STRING)
    private String description;

    /**
     * 项目ID
     */
    @BizField(name = "项目ID", type = BizField.FieldType.INTEGER)
    private Long projectId;

    /**
     * 看板ID（DB 无此列，旧 schema 用 board/list 走 z_task_task_list）
     */
    @TableField("board_id")
    @BizField(name = "看板ID (FK z_task_board.id)", type = BizField.FieldType.INTEGER)
    private Long boardId;

    /**
     * 当前列表ID
     */
    @TableField("list_id")
    @BizField(name = "当前列表ID", type = BizField.FieldType.INTEGER)
    private Long listId;

    /**
     * 优先级:0低,1中,2高,3紧急
     */
    @BizField(name = "优先级:0低,1中,2高,3紧急", type = BizField.FieldType.INTEGER)
    private Integer priority;

    /**
     * 状态:0待办,1进行中,2已完成
     */
    @BizField(name = "状态:0待办,1进行中,2已完成", type = BizField.FieldType.INTEGER)
    private Integer status;

    /**
     * 截止日期
     * <p>DB column is `deadline` (DATETIME, not DATE).
     */
    @TableField("deadline")
    @BizField(name = "截止日期", type = BizField.FieldType.DATE)
    private LocalDate dueDate;

    /**
     * 创建者ID(来自zb-ctc)
     * <p>DB column is `creator_id` (BIGINT, not VARCHAR).
     */
    @TableField("creator_id")
    @BizField(name = "创建者ID(来自zb-ctc)", type = BizField.FieldType.STRING)
    private String creatorId;

    /**
     * 排序位置(用于拖拽排序)
     */
    @TableField("position")
    @BizField(name = "排序位置(用于拖拽排序)", type = BizField.FieldType.STRING)
    private String position;

    /**
     * 完成时间
     */
    @TableField("completed_at")
    @BizField(name = "完成时间", type = BizField.FieldType.DATETIME)
    private LocalDateTime completedAt;

    /**
     * 创建时间
     * <p>DB column is `gmt_create`.
     */
    @TableField(value = "gmt_create", fill = FieldFill.INSERT)
    @BizField(name = "创建时间", type = BizField.FieldType.DATETIME)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     * <p>DB column is `gmt_modified`.
     */
    @TableField(value = "gmt_modified", fill = FieldFill.INSERT_UPDATE)
    @BizField(name = "更新时间", type = BizField.FieldType.DATETIME)
    private LocalDateTime updatedAt;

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

    public String getReleaseTicketId() {
        return releaseTicketId;
    }

    public void setReleaseTicketId(String releaseTicketId) {
        this.releaseTicketId = releaseTicketId;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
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

    public String getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(String creatorId) {
        this.creatorId = creatorId;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}



