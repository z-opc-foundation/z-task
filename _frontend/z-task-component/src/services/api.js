import request from './request'

/* ─────────── 边界命名归一（2026-11-29） ───────────
 * z-task-web 内嵌进宿主（aio / main-starter）时吃宿主全局 Jackson SNAKE_CASE
 * ⇒ wire 上实体键是 snake_case（project_id / due_date / creator_id / parent_task_id…），
 *   camelCase 请求体也会被静默丢字段（此前建任务 projectId 落 null）。
 * standalone z-task-admin 是默认 camelCase ⇒ 归一在 standalone 下是 no-op，两侧通用。
 * 大小写敏感（AI_DELIVERY 这类大写阶段值不在键上，不受影响）；值一律原样。
 */
const CAMEL_TAIL = /_([a-z0-9])/g

const camelKey = (key) => key.replace(CAMEL_TAIL, (_, ch) => ch.toUpperCase())
const snakeKey = (key) => key.replace(/([A-Z])/g, (ch) => `_${ch.toLowerCase()}`)

function mapKeys(value, fn) {
    if (Array.isArray(value)) return value.map((v) => mapKeys(v, fn))
    if (value && typeof value === 'object') {
        const out = {}
        for (const [k, v] of Object.entries(value)) out[fn(k)] = mapKeys(v, fn)
        return out
    }
    return value
}

const toCamel = (v) => mapKeys(v, camelKey)
const toSnake = (v) => mapKeys(v, snakeKey)

// request 已解包 Result.data；所有路径都相对 configureTask({apiBase})，默认 /api。
const requireArray = (data) => {
    if (!Array.isArray(data)) throw new Error('列表响应格式错误')
    return data
}

const requireCreated = (data) => {
    if (!data || data.id == null) throw new Error('创建响应缺少 ID，请确认创建结果后重试')
    return data
}

const requireSuccess = (data) => {
    if (data !== true) throw new Error('操作未成功，请重试')
    return data
}

// ========== 登录 ==========
export const login = (data) => request.post('/auth/login', data)

// ========== 任务管理 ==========
export const getTaskListByList = (listId) =>
    request.get('/task/list', {params: {listId}}).then(toCamel).then(requireArray)

export const getTaskListByProject = (projectId) =>
    request.get('/task/project/list', {params: {projectId}}).then(toCamel).then(requireArray)

export const getTaskListByAssignee = (userId) =>
    request.get('/task/assignee/list', {params: {userId}}).then(toCamel).then(requireArray)

export const createTask = (data) =>
    request.post('/task', toSnake(data)).then(toCamel).then(requireCreated)

export const moveTask = (taskId, targetListId, position) =>
    request.put('/task/move', null, {params: {taskId, targetListId, position}}).then(requireSuccess)

export const addTaskAssignee = (taskId, userId) =>
    request.post('/task/assignees/add', null, {params: {taskId, userId}}).then(requireSuccess)

export const removeTaskAssignee = (taskId, userId) =>
    request.post('/task/assignees/remove', null, {params: {taskId, userId}}).then(requireSuccess)

export const completeTask = (taskId) =>
    request.post('/task/complete', null, {params: {taskId}}).then(requireSuccess)

export const reopenTask = (taskId) =>
    request.post('/task/reopen', null, {params: {taskId}}).then(requireSuccess)

/* ─────────── 全链路机制（2026-11-29）：详情 / 父子 / 产品双视角 / 阶段 ─────────── */

/** 全链路阶段（与后端 Task.PHASES 对齐） */
export const TASK_PHASES = ['DESIGN', 'DEV', 'AI_DELIVERY', 'RELEASE', 'TEST']

export const PHASE_LABELS = {
    DESIGN: '设计',
    DEV: '开发',
    AI_DELIVERY: 'AI交付',
    RELEASE: '发版',
    TEST: '测试',
}

export const PHASE_COLORS = {
    DESIGN: 'purple',
    DEV: 'blue',
    AI_DELIVERY: 'geekblue',
    RELEASE: 'green',
    TEST: 'orange',
}

/** 任务详情（宿主/独立两侧都有真端点，不再用列表兜底扫） */
export const getTaskById = (taskId) =>
    request.get(`/task/${encodeURIComponent(taskId)}`).then(toCamel)

/** 编辑任务（字段留空=不修改） */
export const updateTask = (taskId, data) =>
    request.put(`/task/${encodeURIComponent(taskId)}`, toSnake(data)).then(toCamel)

/** 子任务列表（大 task ↔ 产品级 task 父子） */
export const getChildTasks = (taskId) =>
    request.get('/task/children', {params: {taskId}}).then(toCamel).then(requireArray)

/** 产品视角：按产品编码查任务（projectId 可选） */
export const getTasksByProduct = (productCode, projectId) =>
    request.get('/task/by-product', {params: {productCode, projectId}}).then(toCamel).then(requireArray)

/** 工作空间引入的产品清单（任务 product_code 去重） */
export const getProjectProducts = (projectId) =>
    request.get('/task/products', {params: {projectId}}).then(requireArray)

/** 我的顶层大任务（产品视角挂子任务时选父） */
export const getMyTopLevelTasks = () =>
    request.get('/task/top/list').then(toCamel).then(requireArray)

/** 全链路阶段流转 */
export const updateTaskPhase = (taskId, phase) =>
    request.put('/task/phase', null, {params: {taskId, phase}}).then(toCamel)

/** 删除任务（有子任务时后端拒绝） */
export const deleteTask = (taskId) =>
    request.delete(`/task/${encodeURIComponent(taskId)}`).then(requireSuccess)

// ========== 项目管理 ==========
// ProjectController 从 SSO 会话读取当前用户，不接受调用方指定 userId。
export const getProjectListByUser = () =>
    request.get('/project/user/list').then(toCamel).then(requireArray)

export const createProject = (data) =>
    request.post('/project', toSnake(data)).then(toCamel).then(requireCreated)

// 后端真实端点是 PUT /project?projectId=（没有 PUT /project/{id}）
export const updateProject = (projectId, data) =>
    request.put('/project', toSnake(data), {params: {projectId}}).then(toCamel)

export const archiveProject = (projectId) =>
    request.put('/project/archive', null, {params: {projectId}}).then(requireSuccess)

// 列表隶属看板，不存在按 projectId 查询列表的端点。
export async function getTaskListsByProject(projectId) {
    const boards = requireArray(await request.get('/board/project', {params: {projectId}}).then(toCamel))
    const groups = await Promise.all(boards.map(async board => {
        const lists = requireArray(await request.get('/task-list/board', {params: {boardId: board.id}}).then(toCamel))
        return lists.filter(list => Number(list.isArchived) !== 1).map(list => ({
            ...list,
            boardId: board.id,
            boardName: board.name,
            projectId,
        }))
    }))
    return groups.flat()
}

// TaskController 已有 GET /task/:id；旧链接仍带项目/列表上下文时直接走真端点。
export async function getTaskDetail(taskId, {projectId, listId} = {}) {
    if (projectId || listId) {
        try {
            return await getTaskById(taskId)
        } catch {
            // 旧链接里的项目/列表上下文可能已失效，回退到全量扫
        }
    }
    const findTask = tasks => tasks.find(task => String(task.id) === String(taskId))
    let task
    const projects = await getProjectListByUser()
    for (const project of projects) {
        task = findTask(await getTaskListByProject(project.id))
        if (task) break
    }
    if (!task) throw new Error('未找到任务，或当前用户无权查看所属项目')
    return task
}
