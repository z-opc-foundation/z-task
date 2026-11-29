package com.zifang.z.task.web.api;

import com.zifang.ctc.sso.model.UserInfo;
import com.zifang.util.core.meta.Result;
import com.zifang.z.meta.api.annotation.BizApi;
import com.zifang.z.meta.api.annotation.BizField;
import com.zifang.z.meta.api.annotation.BizParam;
import com.zifang.z.task.core.domain.entity.Task;
import com.zifang.z.task.core.service.TaskService;
import com.zifang.z.task.web.api.request.TaskReq;
import com.zifang.z.task.web.api.response.TaskResp;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 任务管理 Controller (z-task 业务核心).
 * <p>
 * API 基础路径: /api/task
 * 所属模块: z-task-web
 * 鉴权: z-ctc-sso SsoInterceptor 自动拦截, userId 从 request attribute "ssoUser" 读取.
 *
 * <p>主要端点:
 * <ul>
 *   <li>GET /api/task/list — 按任务列表查询任务</li>
 *   <li>GET /api/task/project/list — 按项目查询任务</li>
 *   <li>GET /api/task/assignee/list — 按负责人查询任务</li>
 *   <li>POST /api/task — 创建任务</li>
 *   <li>PUT /api/task/move — 移动任务 (拖拽)</li>
 *   <li>POST /api/task/assignees/add — 添加执行者</li>
 *   <li>POST /api/task/assignees/remove — 移除执行者</li>
 *   <li>POST /api/task/complete — 完成任务</li>
 *   <li>POST /api/task/reopen — 重新打开任务</li>
 * </ul>
 */
@Tag(name = "任务管理")
@RestController("zTaskTaskController")
@RequestMapping("/api/task")
public class TaskController {

    @Resource
    private TaskService zTaskService;

    /**
     * 从 HttpServletRequest 中获取当前登录用户的用户 ID.
     * <p>⚠ 必须用 {@link UserInfo#getUserId()}（数字 ID，z_task_project.manager_id /
     * z_task_project_member.user_id / z_task_task.creator_id 存的都是它），
     * 不能用 getUsername()（登录名）—— 否则按用户过滤的端点全部查空（2026-11-29 实测）。
     *
     * @param request HTTP 请求对象
     * @return 当前用户 ID, 未登录时返回 null
     */
    private String userId(HttpServletRequest request) {
        UserInfo u = (UserInfo) request.getAttribute("ssoUser");
        return u != null ? u.getUserId() : null;
    }

    private TaskResp toResp(Task task) {
        TaskResp resp = new TaskResp();
        BeanUtils.copyProperties(task, resp);
        return resp;
    }

    /**
     * 任务列表 (按任务列表).
     *
     * @param listId 任务列表 ID
     * @return 任务列表
     */
    @Operation(summary = "任务列表（按列表）")
    @GetMapping("/list")
    @BizApi(summary = "任务列表 (按任务列表)", description = "任务列表 (按任务列表).", tags = { "z-task" })
    public Result<List<TaskResp>> listByList(@RequestParam @BizParam(name = "listId", type = BizField.FieldType.INTEGER, description = "任务列表 ID", position = BizParam.Position.QUERY) Long listId) {
        return Result.success(zTaskService.getTasksByList(listId).stream()
                .map(this::toResp).collect(Collectors.toList()));
    }

    /**
     * 任务列表 (按项目).
     *
     * @param projectId 项目 ID
     * @return 任务列表
     */
    @Operation(summary = "任务列表（按项目）")
    @GetMapping("/project/list")
    @BizApi(summary = "任务列表 (按项目)", description = "任务列表 (按项目).", tags = { "z-task" })
    public Result<List<TaskResp>> listByProject(@RequestParam @BizParam(name = "projectId", type = BizField.FieldType.INTEGER, description = "项目 ID", position = BizParam.Position.QUERY) Long projectId) {
        return Result.success(zTaskService.getTasksByProject(projectId).stream()
                .map(this::toResp).collect(Collectors.toList()));
    }

    /**
     * 任务列表 (按负责人).
     *
     * @param userId 负责人用户 ID
     * @param assignee 负责人用户 ID (与 userId 等价的兼容参数)
     * @return 任务列表
     */
    @Operation(summary = "任务列表（按负责人）")
    @GetMapping("/assignee/list")
    @BizApi(summary = "任务列表 (按负责人)", description = "任务列表 (按负责人).", tags = { "z-task" })
    public Result<List<TaskResp>> listByAssignee(
            @RequestParam(value = "userId", required = false)
            @BizParam(name = "userId", type = BizField.FieldType.STRING, description = "负责人用户 ID", position = BizParam.Position.QUERY) String userId,
            @RequestParam(value = "assignee", required = false)
            @BizParam(name = "assignee", type = BizField.FieldType.STRING, description = "负责人用户 ID (与 userId 等价的兼容参数)", position = BizParam.Position.QUERY) String assignee) {
        // E2E 修复: 兼容前端 makeApi('task').listByAssignee(assignee=1) 这种调用 — assignee 和 userId 等价
        String resolved = (assignee != null && !assignee.isEmpty()) ? assignee : userId;
        if (resolved == null || resolved.isEmpty()) {
            return Result.<List<TaskResp>>fail("缺少参数: userId").code(400);
        }
        return Result.success(zTaskService.getTasksByAssignee(resolved).stream()
                .map(this::toResp).collect(Collectors.toList()));
    }

    /**
     * 创建任务.
     *
     * @param req     任务请求体
     * @param request HTTP 请求, 用于提取当前用户
     * @return 创建后的任务
     */
    @Operation(summary = "创建任务")
    @PostMapping
    @BizApi(summary = "创建任务", description = "创建任务.", tags = { "z-task" })
    public Result<TaskResp> create(@RequestBody @BizParam(name = "req", type = BizField.FieldType.STRING, description = "任务请求体", position = BizParam.Position.BODY) TaskReq req, HttpServletRequest request) {
        Task task = new Task();
        BeanUtils.copyProperties(req, task);
        return Result.success(toResp(zTaskService.createTask(task, userId(request))));
    }

    /**
     * 移动任务 (拖拽).
     *
     * @param taskId       任务 ID
     * @param targetListId 目标任务列表 ID
     * @param position     位置 (可选)
     * @param request      HTTP 请求, 用于提取当前用户
     * @return 是否移动成功
     */
    @Operation(summary = "移动任务（拖拽）")
    @PutMapping("/move")
    @BizApi(summary = "移动任务 (拖拽)", description = "移动任务 (拖拽).", tags = { "z-task" })
    public Result<Boolean> move(@RequestParam @BizParam(name = "taskId", type = BizField.FieldType.INTEGER, description = "任务 ID", position = BizParam.Position.QUERY) Long taskId,
                                @RequestParam @BizParam(name = "targetListId", type = BizField.FieldType.INTEGER, description = "目标任务列表 ID", position = BizParam.Position.QUERY) Long targetListId,
                                @RequestParam(required = false)
                                @BizParam(name = "position", type = BizField.FieldType.STRING, description = "位置 (可选)", position = BizParam.Position.QUERY) String position,
                                HttpServletRequest request) {
        return Result.success(zTaskService.moveTask(taskId, targetListId, position, userId(request)));
    }

    /**
     * 添加执行者.
     *
     * @param taskId  任务 ID
     * @param userId  被添加的执行者用户 ID
     * @param request HTTP 请求, 用于提取当前操作人
     * @return 是否添加成功
     */
    @Operation(summary = "添加执行者")
    @PostMapping("/assignees/add")
    @BizApi(summary = "添加执行者", description = "添加执行者.", tags = { "z-task" })
    public Result<Boolean> addAssignee(@RequestParam @BizParam(name = "taskId", type = BizField.FieldType.INTEGER, description = "任务 ID", position = BizParam.Position.QUERY) Long taskId,
                                       @RequestParam @BizParam(name = "userId", type = BizField.FieldType.STRING, description = "被添加的执行者用户 ID", position = BizParam.Position.QUERY) String userId,
                                       HttpServletRequest request) {
        return Result.success(zTaskService.addAssignee(taskId, userId, userId(request)));
    }

    /**
     * 移除执行者.
     *
     * @param taskId  任务 ID
     * @param userId  被移除的执行者用户 ID
     * @param request HTTP 请求, 用于提取当前操作人
     * @return 是否移除成功
     */
    @Operation(summary = "移除执行者")
    @PostMapping("/assignees/remove")
    @BizApi(summary = "移除执行者", description = "移除执行者.", tags = { "z-task" })
    public Result<Boolean> removeAssignee(@RequestParam @BizParam(name = "taskId", type = BizField.FieldType.INTEGER, description = "任务 ID", position = BizParam.Position.QUERY) Long taskId,
                                          @RequestParam @BizParam(name = "userId", type = BizField.FieldType.STRING, description = "被移除的执行者用户 ID", position = BizParam.Position.QUERY) String userId,
                                          HttpServletRequest request) {
        return Result.success(zTaskService.removeAssignee(taskId, userId, userId(request)));
    }

    /**
     * 完成任务.
     *
     * @param taskId  任务 ID
     * @param request HTTP 请求, 用于提取当前用户
     * @return 是否完成成功
     */
    @Operation(summary = "完成任务")
    @PostMapping("/complete")
    @BizApi(summary = "完成任务", description = "完成任务.", tags = { "z-task" })
    public Result<Boolean> complete(@RequestParam @BizParam(name = "taskId", type = BizField.FieldType.INTEGER, description = "任务 ID", position = BizParam.Position.QUERY) Long taskId, HttpServletRequest request) {
        return Result.success(zTaskService.completeTask(taskId, userId(request)));
    }

    /**
     * 重新打开任务.
     *
     * @param taskId  任务 ID
     * @param request HTTP 请求, 用于提取当前用户
     * @return 是否重新打开成功
     */
    @Operation(summary = "重新打开任务")
    @PostMapping("/reopen")
    @BizApi(summary = "重新打开任务", description = "重新打开任务.", tags = { "z-task" })
    public Result<Boolean> reopen(@RequestParam @BizParam(name = "taskId", type = BizField.FieldType.INTEGER, description = "任务 ID", position = BizParam.Position.QUERY) Long taskId, HttpServletRequest request) {
        return Result.success(zTaskService.reopenTask(taskId, userId(request)));
    }

    /* ─────────── 2026-11-29 全链路机制：详情 / 父子 / 产品双视角 / 阶段 ─────────── */

    /**
     * 任务详情.
     *
     * @param id 任务 ID
     * @return 任务
     */
    @Operation(summary = "任务详情")
    @GetMapping("/{id}")
    @BizApi(summary = "任务详情", description = "任务详情.", tags = { "z-task" })
    public Result<TaskResp> detail(@PathVariable("id") Long id) {
        return Result.success(toResp(zTaskService.getTaskDetail(id)));
    }

    /**
     * 编辑任务（标题/描述/优先级/状态/截止/父子/产品/阶段）.
     *
     * @param id      任务 ID
     * @param req     更新请求体（字段留空=不修改）
     * @param request HTTP 请求, 用于提取当前用户
     * @return 更新后的任务
     */
    @Operation(summary = "编辑任务")
    @PutMapping("/{id}")
    @BizApi(summary = "编辑任务", description = "编辑任务（字段留空=不修改）.", tags = { "z-task" })
    public Result<TaskResp> update(@PathVariable("id") Long id,
                                   @RequestBody @BizParam(name = "req", type = BizField.FieldType.STRING, description = "任务请求体", position = BizParam.Position.BODY) TaskReq req,
                                   HttpServletRequest request) {
        Task task = new Task();
        BeanUtils.copyProperties(req, task);
        task.setId(id);
        return Result.success(toResp(zTaskService.updateTask(task, userId(request))));
    }

    /**
     * 子任务列表（大 task ↔ 产品级 task 父子）.
     *
     * @param taskId 父任务 ID
     * @return 直接子任务列表
     */
    @Operation(summary = "子任务列表")
    @GetMapping("/children")
    @BizApi(summary = "子任务列表", description = "子任务列表.", tags = { "z-task" })
    public Result<List<TaskResp>> children(@RequestParam @BizParam(name = "taskId", type = BizField.FieldType.INTEGER, description = "父任务 ID", position = BizParam.Position.QUERY) Long taskId) {
        return Result.success(zTaskService.getChildTasks(taskId).stream()
                .map(this::toResp).collect(Collectors.toList()));
    }

    /**
     * 产品视角：按产品编码查任务（projectId 可选，跨工作空间汇总）.
     *
     * @param productCode 产品编码
     * @param projectId   工作空间 ID（可选）
     * @return 任务列表
     */
    @Operation(summary = "产品视角任务列表")
    @GetMapping("/by-product")
    @BizApi(summary = "产品视角任务列表", description = "按产品编码查任务（projectId 可选）.", tags = { "z-task" })
    public Result<List<TaskResp>> listByProduct(
            @RequestParam @BizParam(name = "productCode", type = BizField.FieldType.STRING, description = "产品编码", position = BizParam.Position.QUERY) String productCode,
            @RequestParam(value = "projectId", required = false)
            @BizParam(name = "projectId", type = BizField.FieldType.INTEGER, description = "工作空间 ID（可选）", position = BizParam.Position.QUERY) Long projectId) {
        return Result.success(zTaskService.getTasksByProduct(productCode, projectId).stream()
                .map(this::toResp).collect(Collectors.toList()));
    }

    /**
     * 工作空间引入的产品清单（任务 product_code 去重）.
     *
     * @param projectId 工作空间 ID
     * @return 产品编码列表
     */
    @Operation(summary = "工作空间产品清单")
    @GetMapping("/products")
    @BizApi(summary = "工作空间产品清单", description = "工作空间引入的产品清单.", tags = { "z-task" })
    public Result<List<String>> products(@RequestParam @BizParam(name = "projectId", type = BizField.FieldType.INTEGER, description = "工作空间 ID", position = BizParam.Position.QUERY) Long projectId) {
        return Result.success(zTaskService.listProjectProducts(projectId));
    }

    /**
     * 我的顶层大任务（产品视角挂子任务时选父）.
     *
     * @param request HTTP 请求, 用于提取当前用户
     * @return 顶层任务列表
     */
    @Operation(summary = "我的顶层大任务")
    @GetMapping("/top/list")
    @BizApi(summary = "我的顶层大任务", description = "我的顶层大任务.", tags = { "z-task" })
    public Result<List<TaskResp>> topList(HttpServletRequest request) {
        return Result.success(zTaskService.getMyTopLevelTasks(userId(request)).stream()
                .map(this::toResp).collect(Collectors.toList()));
    }

    /**
     * 全链路阶段流转（DESIGN → DEV → AI_DELIVERY → RELEASE → TEST）.
     *
     * @param taskId  任务 ID
     * @param phase   目标阶段
     * @param request HTTP 请求, 用于提取当前用户
     * @return 更新后的任务
     */
    @Operation(summary = "任务阶段流转")
    @PutMapping("/phase")
    @BizApi(summary = "任务阶段流转", description = "全链路阶段流转.", tags = { "z-task" })
    public Result<TaskResp> updatePhase(@RequestParam @BizParam(name = "taskId", type = BizField.FieldType.INTEGER, description = "任务 ID", position = BizParam.Position.QUERY) Long taskId,
                                        @RequestParam @BizParam(name = "phase", type = BizField.FieldType.STRING, description = "目标阶段 DESIGN|DEV|AI_DELIVERY|RELEASE|TEST", position = BizParam.Position.QUERY) String phase,
                                        HttpServletRequest request) {
        return Result.success(toResp(zTaskService.updateTaskPhase(taskId, phase, userId(request))));
    }

    /**
     * 删除任务（有子任务时拒绝）.
     *
     * @param id      任务 ID
     * @param request HTTP 请求, 用于提取当前用户
     * @return 是否删除成功
     */
    @Operation(summary = "删除任务")
    @DeleteMapping("/{id}")
    @BizApi(summary = "删除任务", description = "删除任务（有子任务时拒绝）.", tags = { "z-task" })
    public Result<Boolean> delete(@PathVariable("id") Long id, HttpServletRequest request) {
        return Result.success(zTaskService.deleteTask(id, userId(request)));
    }
}



