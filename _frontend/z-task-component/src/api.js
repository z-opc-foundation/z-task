/**
 * z-task 任务 / 项目 API（桶层）。
 *
 * 2026-11-29 起全部**委托给 services/api.js 的归一实现**（读 toCamel / 写 toSnake）：
 * 宿主（aio / main-starter 内嵌 z-task-web）吃全局 Jackson SNAKE_CASE，
 * 此前本桶裸发 camelCase 请求体 ⇒ 建任务 projectId 落 null、详情读 parent_task_id 读不到。
 * 两层 API 合一，组件只 import 本桶。
 */

import * as svc from './services/api'

/** 全链路阶段常量（组件层具名导入用） */
export const TASK_PHASES = svc.TASK_PHASES
export const PHASE_LABELS = svc.PHASE_LABELS
export const PHASE_COLORS = svc.PHASE_COLORS

export const taskApi = {
    // === 项目 ===
    listMyProjects: svc.getProjectListByUser,
    createProject: svc.createProject,
    updateProject: svc.updateProject,
    archiveProject: svc.archiveProject,
    getTaskListsByProject: svc.getTaskListsByProject,

    // === 任务 ===
    listTasksByProject: svc.getTaskListByProject,
    listTasksByList: svc.getTaskListByList,
    listTasksByAssignee: svc.getTaskListByAssignee,
    createTask: svc.createTask,
    completeTask: svc.completeTask,
    reopenTask: svc.reopenTask,
    moveTask: svc.moveTask,
    addTaskAssignee: svc.addTaskAssignee,
    removeTaskAssignee: svc.removeTaskAssignee,

    // === 任务详情 / 编辑 / 删除 ===
    getTaskDetail: svc.getTaskById,
    getTaskById: svc.getTaskById,
    updateTask: svc.updateTask,
    deleteTask: svc.deleteTask,

    // === 全链路机制（2026-11-29）：父子 / 产品双视角 / 阶段 ===
    getChildTasks: svc.getChildTasks,
    getTasksByProduct: svc.getTasksByProduct,
    getProjectProducts: svc.getProjectProducts,
    getMyTopLevelTasks: svc.getMyTopLevelTasks,
    updateTaskPhase: svc.updateTaskPhase,
    TASK_PHASES: svc.TASK_PHASES,
    PHASE_LABELS: svc.PHASE_LABELS,
    PHASE_COLORS: svc.PHASE_COLORS,
}

export default taskApi
