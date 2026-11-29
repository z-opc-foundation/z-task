package com.zifang.z.task.core.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.zifang.z.task.core.domain.entity.Task;

import java.util.List;

/**
 * 任务表 Service
 *
 * @author zifang
 */
public interface TaskService extends IService<Task> {

    /**
     * 创建任务
     *
     * @param task   任务信息
     * @param userId 创建者ID
     * @return 创建后的任务
     */
    Task createTask(Task task, String userId);

    /**
     * 获取列表下的所有任务
     *
     * @param listId 列表ID
     * @return 任务列表
     */
    List<Task> getTasksByList(Long listId);

    /**
     * 获取项目下的所有任务
     *
     * @param projectId 项目ID
     * @return 任务列表
     */
    List<Task> getTasksByProject(Long projectId);

    /**
     * 获取分配给用户的任务
     *
     * @param userId 用户ID
     * @return 任务列表
     */
    List<Task> getTasksByAssignee(String userId);

    /**
     * 移动任务（拖拽排序）
     *
     * @param taskId       任务ID
     * @param targetListId 目标列表ID
     * @param position     位置
     * @param userId       操作用户ID
     * @return 是否成功
     */
    boolean moveTask(Long taskId, Long targetListId, String position, String userId);

    /**
     * 添加任务执行者
     *
     * @param taskId     任务ID
     * @param userId     用户ID
     * @param operatorId 操作者ID
     * @return 是否成功
     */
    boolean addAssignee(Long taskId, String userId, String operatorId);

    /**
     * 移除任务执行者
     *
     * @param taskId     任务ID
     * @param userId     用户ID
     * @param operatorId 操作者ID
     * @return 是否成功
     */
    boolean removeAssignee(Long taskId, String userId, String operatorId);

    /**
     * 完成任务
     *
     * @param taskId 任务ID
     * @param userId 操作用户ID
     * @return 是否成功
     */
    boolean completeTask(Long taskId, String userId);

    /**
     * 重新打开任务
     *
     * @param taskId 任务ID
     * @param userId 操作用户ID
     * @return 是否成功
     */
    boolean reopenTask(Long taskId, String userId);

    /**
     * 任务详情（2026-11-29 全链路机制：前端 TaskDetailDrawer 直取单条）
     *
     * @param taskId 任务ID
     * @return 任务
     */
    Task getTaskDetail(Long taskId);

    /**
     * 子任务列表（大 task ↔ 产品级 task 父子）
     *
     * @param taskId 父任务ID
     * @return 直接子任务列表
     */
    List<Task> getChildTasks(Long taskId);

    /**
     * 产品视角：按产品编码查任务（可选限定工作空间）
     *
     * @param productCode 产品编码
     * @param projectId   工作空间ID（NULL=跨工作空间）
     * @return 任务列表
     */
    List<Task> getTasksByProduct(String productCode, Long projectId);

    /**
     * 工作空间引入的产品清单（任务表 product_code 去重）
     *
     * @param projectId 工作空间ID
     * @return 产品编码列表
     */
    List<String> listProjectProducts(Long projectId);

    /**
     * 我的顶层大任务（跨我参与的工作空间；用于产品视角挂子任务时选父）
     *
     * @param userId 用户ID
     * @return 顶层任务列表（最多 200 条）
     */
    List<Task> getMyTopLevelTasks(String userId);

    /**
     * 编辑任务（标题/描述/优先级/状态/截止/父子/产品/阶段）
     *
     * @param req    更新请求
     * @param userId 操作用户ID
     * @return 更新后的任务
     */
    Task updateTask(Task req, String userId);

    /**
     * 全链路阶段流转（DESIGN → DEV → AI_DELIVERY → RELEASE → TEST）
     *
     * @param taskId 任务ID
     * @param phase  目标阶段
     * @param userId 操作用户ID
     * @return 更新后的任务
     */
    Task updateTaskPhase(Long taskId, String phase, String userId);

    /**
     * 删除任务（有子任务时拒绝，先清子任务）
     *
     * @param taskId 任务ID
     * @param userId 操作用户ID
     * @return 是否成功
     */
    boolean deleteTask(Long taskId, String userId);
}
