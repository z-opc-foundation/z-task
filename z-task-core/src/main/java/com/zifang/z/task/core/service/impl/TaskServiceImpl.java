package com.zifang.z.task.core.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.zifang.util.core.meta.ResultCode;
import com.zifang.z.meta.api.annotation.BizMethod;
import com.zifang.z.task.core.common.exception.BusinessException;
import com.zifang.z.task.core.domain.entity.Task;
import com.zifang.z.task.core.domain.entity.TaskAssignee;
import com.zifang.z.task.core.domain.entity.TaskList;
import com.zifang.z.task.core.domain.entity.Project;
import com.zifang.z.task.core.domain.entity.ProjectMember;
import com.zifang.z.task.core.domain.mapper.ProjectMapper;
import com.zifang.z.task.core.domain.mapper.TaskAssigneeMapper;
import com.zifang.z.task.core.domain.mapper.TaskMapper;
import com.zifang.z.task.core.integration.approval.TaskApprovalGate;
import com.zifang.z.task.core.service.ProjectMemberService;
import com.zifang.z.task.core.service.TaskListService;
import com.zifang.z.task.core.service.TaskService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 任务表 Service 实现
 *
 * @author zifang
 */
@Service("zTaskServiceImpl")
public class TaskServiceImpl extends ServiceImpl<TaskMapper, Task> implements TaskService {

    private static final Logger log = LogManager.getLogger(TaskServiceImpl.class);

    @Autowired
    private TaskAssigneeMapper taskAssigneeMapper;

    @Autowired
    private ProjectMapper projectMapper;

    @Autowired
    private ProjectMemberService projectMemberService;

    @Autowired
    private TaskListService taskListService;

    /** 任务事件通知 (宿主实现, 缺省无实现 = 静默跳过) */
    @Autowired(required = false)
    private ObjectProvider<com.zifang.z.task.core.integration.notify.TaskNotifier> taskNotifier;

    /** 发布审批闸门 (宿主实现, 缺省无实现 = RELEASE 不闸, 行为不变) */
    @Autowired(required = false)
    private ObjectProvider<TaskApprovalGate> approvalGate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "createTask", module = "z-task", description = "", operation = BizMethod.Operation.CREATE)
    public Task createTask(Task task, String userId) {
        // 父子链路（2026-11-29 全链路机制）：产品级子任务从父任务继承工作空间/看板/列表，
        // 且只允许两层（大 task → 产品 task）。
        if (task.getParentTaskId() != null) {
            Task parent = this.getById(task.getParentTaskId());
            if (parent == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "父任务不存在");
            }
            if (parent.getParentTaskId() != null) {
                throw new BusinessException(ResultCode.PARAM_VALID_ERROR, "只支持两层：大任务下不能再挂子任务");
            }
            task.setProjectId(parent.getProjectId());
            if (task.getBoardId() == null) {
                task.setBoardId(parent.getBoardId());
            }
            if (task.getListId() == null) {
                task.setListId(parent.getListId());
            }
        }

        // 获取列表信息（顶层任务必须显式给列表；子任务已从父任务继承）
        TaskList taskList = task.getListId() == null ? null : taskListService.getById(task.getListId());
        if (taskList == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "列表不存在");
        }

        // 检查是否是项目成员
        if (!projectMemberService.isMember(task.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限在该项目中创建任务");
        }

        // 设置默认值
        if (task.getPriority() == null) {
            task.setPriority(1); // 中优先级
        }
        if (task.getStatus() == null) {
            task.setStatus(0); // 待办
        }
        // 产品级子任务默认从设计阶段进入全链路
        if (task.getProductCode() != null && task.getPhase() == null) {
            task.setPhase(Task.PHASE_DESIGN);
        }
        validatePhase(task.getPhase());
        task.setCreatorId(userId);

        // 设置初始位置（排到列表末尾）
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Task::getListId, task.getListId());
        long count = this.count(wrapper);
        task.setPosition(String.valueOf(count));

        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());

        this.save(task);
        log.info("创建任务成功: taskId={}, title={}, listId={}", task.getId(), task.getTitle(), task.getListId());
        return task;
    }

    @Override
    @BizMethod(name = "getTasksByList", module = "z-task", description = "", operation = BizMethod.Operation.QUERY)
    public List<Task> getTasksByList(Long listId) {
        return baseMapper.selectByListId(listId);
    }

    @Override
    @BizMethod(name = "getTasksByProject", module = "z-task", description = "", operation = BizMethod.Operation.QUERY)
    public List<Task> getTasksByProject(Long projectId) {
        return baseMapper.selectByProjectId(projectId);
    }

    @Override
    @BizMethod(name = "getTasksByAssignee", module = "z-task", description = "", operation = BizMethod.Operation.QUERY)
    public List<Task> getTasksByAssignee(String userId) {
        return baseMapper.selectByAssignee(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "moveTask", module = "z-task", description = "", operation = BizMethod.Operation.ACTION)
    public boolean moveTask(Long taskId, Long targetListId, String position, String userId) {
        Task task = this.getById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }

        // 检查是否是项目成员
        if (!projectMemberService.isMember(task.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限移动该任务");
        }

        // 如果是跨列表移动，更新列表ID
        if (!task.getListId().equals(targetListId)) {
            // 更新任务状态和位置
            baseMapper.updatePosition(taskId, targetListId, position);
            log.info("移动任务跨列表: taskId={}, fromList={}, toList={}, position={}",
                    taskId, task.getListId(), targetListId, position);
        } else {
            // 同列表内移动，只更新位置
            baseMapper.updatePosition(taskId, targetListId, position);
            log.info("移动任务同列表: taskId={}, listId={}, position={}", taskId, targetListId, position);
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "addAssignee", module = "z-task", description = "", operation = BizMethod.Operation.CREATE)
    public boolean addAssignee(Long taskId, String userId, String operatorId) {
        Task task = this.getById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }

        // 检查操作者是否是项目成员
        if (!projectMemberService.isMember(task.getProjectId(), operatorId)) {
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限修改该任务");
        }

        // 检查要添加的用户是否是项目成员
        if (!projectMemberService.isMember(task.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.PARAM_VALID_ERROR, "该用户不在项目中");
        }

        // 检查是否已经是执行者
        // 复合键 (task_id, user_id) 无单一主键, MP selectById 不注册 → 用条件查询
        TaskAssignee exist = taskAssigneeMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TaskAssignee>()
                        .eq(TaskAssignee::getTaskId, taskId)
                        .eq(TaskAssignee::getUserId, userId));
        if (exist != null) {
            throw new BusinessException(ResultCode.PARAM_VALID_ERROR, "该用户已经是执行者");
        }

        // 添加执行者
        TaskAssignee assignee = new TaskAssignee();
        assignee.setTaskId(taskId);
        assignee.setUserId(userId);
        taskAssigneeMapper.insert(assignee);

        notifyAssigned(taskId, userId);
        log.info("添加任务执行者成功: taskId={}, userId={}, operatorId={}", taskId, userId, operatorId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "removeAssignee", module = "z-task", description = "", operation = BizMethod.Operation.DELETE)
    public boolean removeAssignee(Long taskId, String userId, String operatorId) {
        Task task = this.getById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }

        // 检查权限（执行者本人、任务创建者、项目所有者/管理员可以移除）
        if (!userId.equals(operatorId) && !task.getCreatorId().equals(operatorId)) {
            // TODO: 检查是否是项目所有者或管理员
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限移除执行者");
        }

        // 删除执行者
        LambdaQueryWrapper<TaskAssignee> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TaskAssignee::getTaskId, taskId);
        wrapper.eq(TaskAssignee::getUserId, userId);
        taskAssigneeMapper.delete(wrapper);

        log.info("移除任务执行者成功: taskId={}, userId={}, operatorId={}", taskId, userId, operatorId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "completeTask", module = "z-task", description = "", operation = BizMethod.Operation.ACTION)
    public boolean completeTask(Long taskId, String userId) {
        Task task = this.getById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }

        // 检查是否是项目成员
        if (!projectMemberService.isMember(task.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限完成该任务");
        }

        task.setStatus(2); // 已完成
        task.setCompletedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());

        boolean success = this.updateById(task);
        if (success) {
            log.info("完成任务成功: taskId={}, operatorId={}", taskId, userId);
        }
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "reopenTask", module = "z-task", description = "", operation = BizMethod.Operation.ACTION)
    public boolean reopenTask(Long taskId, String userId) {
        Task task = this.getById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }

        // 检查是否是项目成员
        if (!projectMemberService.isMember(task.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限重新打开该任务");
        }

        task.setStatus(0); // 待办
        task.setCompletedAt(null);
        task.setUpdatedAt(LocalDateTime.now());

        boolean success = this.updateById(task);
        if (success) {
            log.info("重新打开任务成功: taskId={}, operatorId={}", taskId, userId);
        }
        return success;
    }

    /* ─────────── 2026-11-29 全链路机制：父子 / 产品绑定 / 双视角 / 阶段 ─────────── */

    @Override
    @BizMethod(name = "getTaskDetail", module = "z-task", description = "", operation = BizMethod.Operation.QUERY)
    public Task getTaskDetail(Long taskId) {
        Task task = this.getById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }
        return task;
    }

    @Override
    @BizMethod(name = "getChildTasks", module = "z-task", description = "", operation = BizMethod.Operation.QUERY)
    public List<Task> getChildTasks(Long taskId) {
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Task::getParentTaskId, taskId);
        wrapper.orderByAsc(Task::getId);
        return this.list(wrapper);
    }

    @Override
    @BizMethod(name = "getTasksByProduct", module = "z-task", description = "", operation = BizMethod.Operation.QUERY)
    public List<Task> getTasksByProduct(String productCode, Long projectId) {
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Task::getProductCode, productCode);
        if (projectId != null) {
            wrapper.eq(Task::getProjectId, projectId);
        }
        wrapper.orderByDesc(Task::getId);
        return this.list(wrapper);
    }

    @Override
    @BizMethod(name = "listProjectProducts", module = "z-task", description = "", operation = BizMethod.Operation.QUERY)
    public List<String> listProjectProducts(Long projectId) {
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Task::getProjectId, projectId);
        wrapper.isNotNull(Task::getProductCode);
        wrapper.select(Task::getProductCode);
        return this.list(wrapper).stream()
                .map(Task::getProductCode)
                .filter(code -> code != null && !code.isEmpty())
                .distinct()
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    @BizMethod(name = "getMyTopLevelTasks", module = "z-task", description = "", operation = BizMethod.Operation.QUERY)
    public List<Task> getMyTopLevelTasks(String userId) {
        // 我的空间 = 我参与的（成员表）∪ 我管理的（manager_id）；/user/list 同口径
        java.util.Set<Long> projectIds = new java.util.HashSet<>();
        for (ProjectMember m : projectMemberService.list(
                new LambdaQueryWrapper<ProjectMember>().eq(ProjectMember::getUserId, userId))) {
            projectIds.add(m.getProjectId());
        }
        projectIds.addAll(projectMapper.selectList(
                        new LambdaQueryWrapper<Project>().eq(Project::getOwnerId, userId))
                .stream().map(Project::getId).collect(java.util.stream.Collectors.toList()));
        if (projectIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNull(Task::getParentTaskId);
        wrapper.in(Task::getProjectId, projectIds);
        wrapper.orderByDesc(Task::getId);
        wrapper.last("LIMIT 200");
        return this.list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "updateTask", module = "z-task", description = "", operation = BizMethod.Operation.UPDATE)
    public Task updateTask(Task req, String userId) {
        Task task = this.getById(req.getId());
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }
        if (!projectMemberService.isMember(task.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限编辑该任务");
        }
        if (req.getTitle() != null) {
            task.setTitle(req.getTitle());
        }
        if (req.getDescription() != null) {
            task.setDescription(req.getDescription());
        }
        if (req.getPriority() != null) {
            task.setPriority(req.getPriority());
        }
        if (req.getStatus() != null) {
            task.setStatus(req.getStatus());
        }
        if (req.getDueDate() != null) {
            task.setDueDate(req.getDueDate());
        }
        if (req.getProductCode() != null) {
            task.setProductCode(req.getProductCode());
        }
        if (req.getPhase() != null) {
            validatePhase(req.getPhase());
            task.setPhase(req.getPhase());
        }
        // 换父：只允许在同一工作空间的顶层大任务之间移动
        if (req.getParentTaskId() != null && !req.getParentTaskId().equals(task.getParentTaskId())) {
            Task parent = this.getById(req.getParentTaskId());
            if (parent == null || parent.getParentTaskId() != null) {
                throw new BusinessException(ResultCode.PARAM_VALID_ERROR, "父任务不存在或不是顶层任务");
            }
            if (!parent.getProjectId().equals(task.getProjectId())) {
                throw new BusinessException(ResultCode.PARAM_VALID_ERROR, "子任务不能跨工作空间换父");
            }
            task.setParentTaskId(req.getParentTaskId());
        }
        task.setUpdatedAt(LocalDateTime.now());
        this.updateById(task);
        log.info("编辑任务成功: taskId={}, operatorId={}", task.getId(), userId);
        return task;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "updateTaskPhase", module = "z-task", description = "", operation = BizMethod.Operation.ACTION)
    public Task updateTaskPhase(Long taskId, String phase, String userId) {
        Task task = this.getById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }
        if (!projectMemberService.isMember(task.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限流转该任务");
        }
        validatePhase(phase);
        if (Task.PHASE_RELEASE.equals(phase) && !Task.PHASE_RELEASE.equals(task.getPhase())) {
            applyReleaseGate(task, userId);
        }
        task.setPhase(phase);
        task.setUpdatedAt(LocalDateTime.now());
        this.updateById(task);
        log.info("任务阶段流转成功: taskId={}, phase={}, operatorId={}", taskId, phase, userId);
        return task;
    }

    /**
     * RELEASE 闸门：宿主装配了 {@link TaskApprovalGate} 时「先票后放行」。
     * 无票 ⇒ 开票并拒绝本次流转（票+票号走 REQUIRES_NEW 先落库，外层回滚不影响）；
     * PENDING ⇒ 拒绝并提示；APPROVED ⇒ 清票列放行；REJECTED ⇒ 视同无票重开一张。
     */
    private void applyReleaseGate(Task task, String userId) {
        TaskApprovalGate gate = approvalGate != null ? approvalGate.getIfAvailable() : null;
        if (gate == null || !gate.isAvailable()) {
            return;
        }
        String existing = task.getReleaseTicketId();
        if (existing != null && !existing.trim().isEmpty()) {
            TaskApprovalGate.TicketVerdict verdict = gate.checkReleaseApproval(existing);
            if (TaskApprovalGate.DECISION_APPROVED.equals(verdict.decision())) {
                this.update(new LambdaUpdateWrapper<Task>()
                        .eq(Task::getId, task.getId())
                        .set(Task::getReleaseTicketId, null));
                task.setReleaseTicketId(null);
                log.info("发布审批通过, 放行 RELEASE: taskId={}, ticket={}", task.getId(), verdict.ticketCode());
                return;
            }
            if (TaskApprovalGate.DECISION_PENDING.equals(verdict.decision())) {
                throw new BusinessException(ResultCode.REQ_REJECT,
                        "发布审批中（票 " + verdict.ticketCode() + "）：审批通过后再次流转即可进入 RELEASE");
            }
            log.info("发布审批被驳回, 重新开票: taskId={}, ticket={}", task.getId(), verdict.ticketCode());
        }
        TaskApprovalGate.TicketRef ref = newReleaseTicket(gate, task, userId);
        throw new BusinessException(ResultCode.REQ_REJECT,
                "进入 RELEASE 需发布审批（票 " + ref.ticketCode() + "）：审批通过后再次流转即可");
    }

    /** 开票+落票号必须先于本方法抛出的 REQ_REJECT 落库 ⇒ REQUIRES_NEW 独立提交。 */
    private TaskApprovalGate.TicketRef newReleaseTicket(TaskApprovalGate gate, Task task, String userId) {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        TaskApprovalGate.TicketRef ref = tx.execute(status ->
                gate.requestReleaseApproval(task.getId(), task.getTitle(), task.getProductCode(), userId));
        if (ref == null || ref.ticketId() == null || ref.ticketId().trim().isEmpty()) {
            throw new BusinessException(ResultCode.REQ_REJECT, "发布审批开票失败, 请稍后重试");
        }
        task.setReleaseTicketId(ref.ticketId());
        this.updateById(task);
        return ref;
    }

    private void validatePhase(String phase) {
        if (phase == null || phase.isEmpty()) {
            return;
        }
        if (!Task.PHASES.contains(phase)) {
            throw new BusinessException(ResultCode.PARAM_VALID_ERROR,
                    "非法阶段: " + phase + "，允许值 " + Task.PHASES);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @BizMethod(name = "deleteTask", module = "z-task", description = "", operation = BizMethod.Operation.DELETE)
    public boolean deleteTask(Long taskId, String userId) {
        Task task = this.getById(taskId);
        if (task == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "任务不存在");
        }
        if (!projectMemberService.isMember(task.getProjectId(), userId)) {
            throw new BusinessException(ResultCode.REQ_REJECT, "无权限删除该任务");
        }
        long childCount = this.count(new LambdaQueryWrapper<Task>().eq(Task::getParentTaskId, taskId));
        if (childCount > 0) {
            throw new BusinessException(ResultCode.PARAM_VALID_ERROR,
                    "该任务下还有 " + childCount + " 个子任务，先处理子任务再删除");
        }
        // 执行者关联一并清掉（Task 本体无逻辑删除列）
        taskAssigneeMapper.delete(new LambdaQueryWrapper<TaskAssignee>().eq(TaskAssignee::getTaskId, taskId));
        this.removeById(taskId);
        log.info("删除任务成功: taskId={}, operatorId={}", taskId, userId);
        return true;
    }

    /**
     * 分派通知 (SPI): 通知失败绝不阻断任务主链路; 宿主未装配实现时静默.
     */
    private void notifyAssigned(Long taskId, String assigneeUserId) {
        com.zifang.z.task.core.integration.notify.TaskNotifier notifier =
                taskNotifier == null ? null : taskNotifier.getIfAvailable();
        if (notifier == null || !notifier.isAvailable()) {
            return;
        }
        try {
            Task task = this.getById(taskId);
            if (task == null) {
                return;
            }
            String projectName = null;
            if (task.getProjectId() != null) {
                com.zifang.z.task.core.domain.entity.Project project =
                        projectMapper.selectById(task.getProjectId());
                projectName = project == null ? null : project.getName();
            }
            notifier.notifyTaskAssigned(task, assigneeUserId, projectName);
        } catch (Exception e) {
            log.warn("任务分派通知失败 (不阻断主链路): taskId={} assignee={} err={}",
                    taskId, assigneeUserId, e.getMessage());
        }
    }
}



