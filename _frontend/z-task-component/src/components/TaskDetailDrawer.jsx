import {useEffect, useState} from 'react'
import {Button, Descriptions, Drawer, message, Popconfirm, Space, Steps, Tag, Typography} from 'antd'
import {CheckOutlined, DeleteOutlined, EditOutlined} from '@ant-design/icons'
import {PHASE_COLORS, PHASE_LABELS, TASK_PHASES, taskApi} from '../api'

const {Paragraph} = Typography

const STATUS_MAP = {
    0: {label: '待办', color: 'default'},
    1: {label: '进行中', color: 'blue'},
    2: {label: '已完成', color: 'green'},
}

const PRIORITY_MAP = {
    1: {label: '低', color: 'default'},
    2: {label: '中', color: 'orange'},
    3: {label: '高', color: 'red'},
}

/**
 * 任务详情 Drawer
 *
 * 2026-11-29 全链路机制：产品绑定 + 阶段步进条（点击流转）+ 子任务列表。
 *
 * Props:
 *   - taskId: number        任务 ID
 *   - open: boolean         是否打开
 *   - onClose: () => void   关闭回调
 *   - onChanged: () => void 数据变更后刷新列表
 *   - onEdit: (task) => void 点击编辑
 */
export default function TaskDetailDrawer({taskId, open, onClose, onChanged, onEdit}) {
    const [task, setTask] = useState(null)
    const [children, setChildren] = useState([])
    const [loading, setLoading] = useState(false)

    useEffect(() => {
        if (!open || !taskId) return
        setLoading(true)
        Promise.all([
            taskApi.getTaskDetail(taskId),
            taskApi.getChildTasks(taskId).catch(() => []),
        ])
            .then(([detail, kids]) => {
                setTask(detail?.data || detail)
                setChildren(kids?.data || kids || [])
            })
            .catch(() => setTask(null))
            .finally(() => setLoading(false))
    }, [open, taskId])

    const handleComplete = async () => {
        try {
            await taskApi.completeTask(taskId)
            setTask(prev => ({...prev, status: 2}))
            onChanged?.()
        } catch { /* ignore */
        }
    }

    const handleDelete = async () => {
        try {
            await taskApi.deleteTask(taskId)
            onChanged?.()
            onClose?.()
        } catch (e) {
            // 有子任务时后端会拒绝并带原因
            message.error('删除失败: ' + (e?.message || e))
        }
    }

    const handlePhase = async (phase) => {
        try {
            const updated = await taskApi.updateTaskPhase(taskId, phase)
            setTask(updated?.data || updated)
            onChanged?.()
        } catch (e) {
            message.error('阶段流转失败: ' + (e?.message || e))
        }
    }

    const status = STATUS_MAP[task?.status] || STATUS_MAP[0]
    const priority = PRIORITY_MAP[task?.priority] || PRIORITY_MAP[1]
    const phaseIndex = task?.phase ? TASK_PHASES.indexOf(task.phase) : -1

    return (
        <Drawer
            title={task?.title || '任务详情'}
            size="large"
            open={open}
            onClose={onClose}
            loading={loading}
            footer={
                <div style={{display: 'flex', justifyContent: 'space-between'}}>
                    <Popconfirm
                        title="确认删除此任务?"
                        onConfirm={handleDelete}
                        okText="删除"
                        cancelText="取消"
                        okButtonProps={{danger: true}}
                    >
                        <Button danger icon={<DeleteOutlined/>}>删除</Button>
                    </Popconfirm>
                    <Space>
                        {task?.status !== 2 && (
                            <Button type="primary" icon={<CheckOutlined/>} onClick={handleComplete}>
                                完成任务
                            </Button>
                        )}
                        <Button icon={<EditOutlined/>} onClick={() => onEdit?.(task)}>
                            编辑
                        </Button>
                    </Space>
                </div>
            }
        >
            {task && (
                <>
                    <Descriptions column={2} bordered size="small" style={{marginBottom: 24}}>
                        <Descriptions.Item label="状态">
                            <Tag color={status.color}>{status.label}</Tag>
                        </Descriptions.Item>
                        <Descriptions.Item label="优先级">
                            <Tag color={priority.color}>{priority.label}</Tag>
                        </Descriptions.Item>
                        <Descriptions.Item label="项目 ID">{task.projectId}</Descriptions.Item>
                        <Descriptions.Item label="列表 ID">{task.listId ?? '-'}</Descriptions.Item>
                        <Descriptions.Item label="产品">
                            {task.productCode ? <Tag color="purple">{task.productCode}</Tag> : '-'}
                        </Descriptions.Item>
                        <Descriptions.Item label="父任务">
                            {task.parentTaskId ? `#${task.parentTaskId}` : '（顶层大任务）'}
                        </Descriptions.Item>
                        <Descriptions.Item label="截止时间" span={2}>
                            {task.dueDate || '未设置'}
                        </Descriptions.Item>
                        <Descriptions.Item label="创建时间">{task.createdAt || '-'}</Descriptions.Item>
                        <Descriptions.Item label="更新时间">{task.updatedAt || '-'}</Descriptions.Item>
                    </Descriptions>

                    {/* 全链路阶段：设计 → 开发 → AI交付 → 发版 → 测试（点击流转） */}
                    <div style={{marginBottom: 24}}>
                        <div style={{fontWeight: 600, marginBottom: 8}}>全链路阶段</div>
                        <Steps
                            size="small"
                            items={TASK_PHASES.map((p) => ({title: PHASE_LABELS[p]}))}
                            current={phaseIndex}
                            onChange={(idx) => handlePhase(TASK_PHASES[idx])}
                        />
                    </div>

                    {/* 子任务（大 task ↔ 产品级 task 父子） */}
                    {children.length > 0 && (
                        <div style={{marginBottom: 24}}>
                            <div style={{fontWeight: 600, marginBottom: 8}}>子任务（{children.length}）</div>
                            {children.map((c) => (
                                <div key={c.id} style={{display: 'flex', gap: 8, alignItems: 'center', padding: '4px 0'}}>
                                    <Tag style={{color: '#8c8c8c'}}>{c.id}</Tag>
                                    <span style={{flex: 1}}>{c.title}</span>
                                    {c.productCode && <Tag color="purple">{c.productCode}</Tag>}
                                    {c.phase && <Tag color={PHASE_COLORS[c.phase] || 'default'}>{PHASE_LABELS[c.phase] || c.phase}</Tag>}
                                    <Tag color={STATUS_MAP[c.status]?.color || 'default'}>{STATUS_MAP[c.status]?.label || c.status}</Tag>
                                </div>
                            ))}
                        </div>
                    )}

                    {task.description && (
                        <div style={{marginBottom: 24}}>
                            <div style={{fontWeight: 600, marginBottom: 8}}>描述</div>
                            <Paragraph style={{whiteSpace: 'pre-wrap', color: '#595959'}}>
                                {task.description}
                            </Paragraph>
                        </div>
                    )}
                </>
            )}
        </Drawer>
    )
}
