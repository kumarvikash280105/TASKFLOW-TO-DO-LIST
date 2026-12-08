window.TaskFlow = window.TaskFlow || {};

(function (TF) {
    const state = {
        page: 0,
        size: 10,
        search: '',
        title: '',
        status: '',
        priority: '',
        categoryId: '',
        overdueOnly: false,
        duePreset: '', // '' | today | tomorrow | week | nodate | custom
        dueDate: '',
        recentDays: '',
        sortBy: 'createdAt',
        sortDir: 'desc',
        mode: 'tasks', // tasks | today | upcoming | completed
        currentTasks: [],
        categories: []
    };

    let dragSourceId = null;

    async function loadCategoriesCache() {
        state.categories = await TF.api.get('/api/categories');
        return state.categories;
    }

    function populateCategoryDropdown(selectEl, includeAllOption = true) {
        if (!selectEl) return;
        const prev = selectEl.value;
        selectEl.innerHTML = includeAllOption
            ? '<option value="">All Categories</option>'
            : '<option value="">Uncategorized</option>';
        state.categories.forEach(c => {
            const opt = document.createElement('option');
            opt.value = c.id;
            opt.textContent = c.name;
            selectEl.appendChild(opt);
        });
        if (prev) selectEl.value = prev;
    }

    function resetFilterState(mode) {
        state.search = '';
        state.title = '';
        state.categoryId = '';
        state.priority = '';
        state.status = mode === 'completed' ? 'COMPLETED' : '';
        state.overdueOnly = false;
        state.duePreset = '';
        state.dueDate = '';
        state.recentDays = '';
        state.sortBy = 'createdAt';
        state.sortDir = 'desc';
        state.page = 0;
    }

    function buildFilterParams(includePaging = false) {
        const params = new URLSearchParams();
        if (includePaging) {
            params.set('page', state.page);
            params.set('size', state.size);
            params.set('sortBy', state.sortBy);
            params.set('sortDir', state.sortDir);
        }
        if (state.search.trim()) params.set('search', state.search.trim());
        if (state.title.trim()) params.set('title', state.title.trim());
        if (state.status) params.set('status', state.status);
        if (state.priority) params.set('priority', state.priority);
        if (state.categoryId) params.set('categoryId', state.categoryId);
        if (state.overdueOnly) params.set('overdueOnly', 'true');
        if (state.recentDays) params.set('recentDays', state.recentDays);

        const today = new Date();
        const iso = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
        if (state.duePreset === 'today') {
            params.set('dueDate', iso(today));
        } else if (state.duePreset === 'tomorrow') {
            const tmr = new Date(today);
            tmr.setDate(today.getDate() + 1);
            params.set('dueDate', iso(tmr));
        } else if (state.duePreset === 'week') {
            const end = new Date(today);
            end.setDate(today.getDate() + 7);
            params.set('dueFrom', iso(today));
            params.set('dueTo', iso(end));
        } else if (state.duePreset === 'nodate') {
            params.set('noDueDate', 'true');
        } else if (state.duePreset === 'custom' && state.dueDate) {
            params.set('dueDate', state.dueDate);
        }
        return params;
    }

    async function renderTasksView(mode = 'tasks', presetFilter = {}) {
        state.mode = mode;
        if (presetFilter.resetFilters) {
            resetFilterState(mode);
        }
        if (presetFilter.search !== undefined) state.search = String(presetFilter.search || '');
        if (presetFilter.categoryId !== undefined) state.categoryId = String(presetFilter.categoryId || '');
        if (presetFilter.status !== undefined) state.status = presetFilter.status;
        if (presetFilter.overdueOnly !== undefined) state.overdueOnly = Boolean(presetFilter.overdueOnly);
        if (presetFilter.page !== undefined) state.page = presetFilter.page;

        await loadCategoriesCache();
        const container = document.getElementById('viewContainer');

        const isFullList = mode === 'tasks' || mode === 'completed';
        if (mode === 'completed') {
            state.status = 'COMPLETED';
        } else if (mode === 'tasks' && presetFilter.resetStatus) {
            state.status = '';
        }

        const headerMap = {
            tasks: { title: 'My Tasks', sub: 'Advanced search, multi-criteria filters, sorting, drag-reorder, and export.' },
            today: { title: "Today's Tasks", sub: 'Tasks scheduled for today.' },
            upcoming: { title: 'Upcoming Tasks', sub: 'Tasks due in the next 14 days.' },
            completed: { title: 'Completed Tasks', sub: 'Review everything you have accomplished.' }
        }[mode];

        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">${TF.esc(headerMap.title)}</h2>
                    <p class="text-secondary small mb-0">${TF.esc(headerMap.sub)}</p>
                </div>
                <div class="d-flex flex-wrap gap-2">
                    <button class="btn btn-outline-primary btn-sm" id="fromTemplateBtn"><i class="bi bi-file-earmark-plus me-1"></i>From Template</button>
                    <button class="btn btn-outline-secondary btn-sm" id="exportPdfBtn"><i class="bi bi-file-earmark-pdf me-1"></i>Export PDF</button>
                    <button class="btn btn-outline-secondary btn-sm" id="exportExcelBtn"><i class="bi bi-file-earmark-excel me-1"></i>Export Excel</button>
                    <button class="btn btn-primary btn-sm fw-semibold" id="addTaskViewBtn"><i class="bi bi-plus-lg me-1"></i>Add Task</button>
                </div>
            </div>

            <div class="d-flex flex-wrap gap-1 mb-3">
                <button class="btn btn-sm ${mode === 'tasks' ? 'btn-primary' : 'btn-outline-secondary'} js-task-subtab" data-subview="tasks">All Tasks</button>
                <button class="btn btn-sm ${mode === 'today' ? 'btn-primary' : 'btn-outline-secondary'} js-task-subtab" data-subview="today"><i class="bi bi-sun me-1"></i>Today's Tasks</button>
                <button class="btn btn-sm ${mode === 'upcoming' ? 'btn-primary' : 'btn-outline-secondary'} js-task-subtab" data-subview="upcoming"><i class="bi bi-calendar-week me-1"></i>Upcoming</button>
                <button class="btn btn-sm ${mode === 'completed' ? 'btn-primary' : 'btn-outline-secondary'} js-task-subtab" data-subview="completed"><i class="bi bi-check-circle me-1"></i>Completed</button>
                <button class="btn btn-sm btn-outline-primary ms-auto js-task-subtab" data-subview="kanban"><i class="bi bi-kanban me-1"></i>Kanban Board</button>
            </div>

            ${isFullList ? `
            <div class="tf-card mb-3">
                <div class="row g-2 align-items-end mb-2">
                    <div class="col-md-3">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Task Title</label>
                        <input type="text" id="filterTitle" class="form-control form-control-sm" placeholder="Filter by title..." value="${TF.esc(state.title)}">
                    </div>
                    <div class="col-md-3">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Keyword Search</label>
                        <input type="text" id="filterSearch" class="form-control form-control-sm" placeholder="Title, description, notes..." value="${TF.esc(state.search)}">
                    </div>
                    <div class="col-md-2">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Category</label>
                        <select id="filterCategory" class="form-select form-select-sm"></select>
                    </div>
                    <div class="col-md-2">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Priority</label>
                        <select id="filterPriority" class="form-select form-select-sm">
                            <option value="">All Priorities</option>
                            <option value="HIGH">High</option>
                            <option value="MEDIUM">Medium</option>
                            <option value="LOW">Low</option>
                        </select>
                    </div>
                    <div class="col-md-2">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Completion Status</label>
                        <select id="filterStatus" class="form-select form-select-sm" ${mode === 'completed' ? 'disabled' : ''}>
                            <option value="">All Statuses</option>
                            <option value="PENDING">Pending</option>
                            <option value="IN_PROGRESS">In Progress</option>
                            <option value="COMPLETED">Completed</option>
                            <option value="ON_HOLD">On Hold</option>
                            <option value="CANCELLED">Cancelled</option>
                        </select>
                    </div>
                </div>

                <div class="row g-2 align-items-end">
                    <div class="col-md-3">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Due Date</label>
                        <select id="filterDuePreset" class="form-select form-select-sm">
                            <option value="">Any Due Date</option>
                            <option value="today">Due Today</option>
                            <option value="tomorrow">Due Tomorrow</option>
                            <option value="week">Due Next 7 Days</option>
                            <option value="nodate">No Due Date</option>
                            <option value="custom">Specific Date...</option>
                        </select>
                    </div>
                    <div class="col-md-2 ${state.duePreset === 'custom' ? '' : 'd-none'}" id="filterDueDateWrap">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Pick Date</label>
                        <input type="date" id="filterDueDate" class="form-control form-control-sm" value="${TF.esc(state.dueDate)}">
                    </div>
                    <div class="col-md-2">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Recently Created</label>
                        <select id="filterRecentDays" class="form-select form-select-sm">
                            <option value="">All Time</option>
                            <option value="1">Last 24 Hours</option>
                            <option value="3">Last 3 Days</option>
                            <option value="7">Last 7 Days</option>
                            <option value="30">Last 30 Days</option>
                        </select>
                    </div>
                    <div class="col-md-3">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Sort By</label>
                        <select id="filterSort" class="form-select form-select-sm">
                            <option value="createdAt:desc">Newest First</option>
                            <option value="createdAt:asc">Oldest First</option>
                            <option value="priority:asc">Priority (High → Low)</option>
                            <option value="dueDate:asc">Due Date (Earliest First)</option>
                            <option value="dueDate:desc">Due Date (Latest First)</option>
                            <option value="title:asc">Alphabetical Order (A → Z)</option>
                            <option value="title:desc">Alphabetical Order (Z → A)</option>
                            <option value="sortOrder:asc">Custom Drag Order</option>
                        </select>
                    </div>
                    <div class="col-md-2 d-grid">
                        <button class="btn btn-outline-secondary btn-sm" id="resetFiltersBtn" title="Reset all filters">
                            <i class="bi bi-arrow-counterclockwise me-1"></i>Reset
                        </button>
                    </div>
                </div>

                <div class="mt-2 pt-2 border-top d-flex flex-wrap align-items-center justify-content-between gap-2">
                    <div class="form-check form-switch mb-0">
                        <input class="form-check-input" type="checkbox" id="filterOverdue" ${state.overdueOnly ? 'checked' : ''}>
                        <label class="form-check-label small" for="filterOverdue">Overdue tasks only</label>
                    </div>
                    <span class="tf-xs text-secondary"><i class="bi bi-grip-vertical"></i> Drag rows to reorder tasks</span>
                </div>
            </div>` : ''}

            <div id="taskListContainer"></div>
            <div id="taskPagination" class="d-flex justify-content-between align-items-center mt-3"></div>
        `;

        document.getElementById('addTaskViewBtn').addEventListener('click', () => openTaskModal(null, mode === 'today' ? new Date().toISOString().slice(0, 10) : null));
        document.getElementById('fromTemplateBtn').addEventListener('click', () => openPickTemplateModal());
        document.getElementById('exportPdfBtn').addEventListener('click', () => exportTasks('pdf'));
        document.getElementById('exportExcelBtn').addEventListener('click', () => exportTasks('excel'));
        container.querySelectorAll('.js-task-subtab').forEach(btn => {
            btn.addEventListener('click', () => {
                const sub = btn.dataset.subview;
                TF.navigateTo(sub, sub === 'tasks' ? { resetFilters: true } : {});
            });
        });

        if (isFullList) {
            populateCategoryDropdown(document.getElementById('filterCategory'), true);
            document.getElementById('filterCategory').value = state.categoryId;
            document.getElementById('filterPriority').value = state.priority;
            document.getElementById('filterStatus').value = state.status;
            document.getElementById('filterDuePreset').value = state.duePreset;
            document.getElementById('filterRecentDays').value = state.recentDays;
            document.getElementById('filterSort').value = `${state.sortBy}:${state.sortDir}`;

            let titleTimer = null;
            document.getElementById('filterTitle').addEventListener('input', (e) => {
                clearTimeout(titleTimer);
                titleTimer = setTimeout(() => {
                    state.title = e.target.value;
                    state.page = 0;
                    fetchAndDrawTasks();
                }, 250);
            });

            let searchTimer = null;
            document.getElementById('filterSearch').addEventListener('input', (e) => {
                clearTimeout(searchTimer);
                searchTimer = setTimeout(() => {
                    state.search = e.target.value;
                    state.page = 0;
                    fetchAndDrawTasks();
                }, 250);
            });
            document.getElementById('filterCategory').addEventListener('change', (e) => {
                state.categoryId = e.target.value;
                state.page = 0;
                fetchAndDrawTasks();
            });
            document.getElementById('filterPriority').addEventListener('change', (e) => {
                state.priority = e.target.value;
                state.page = 0;
                fetchAndDrawTasks();
            });
            document.getElementById('filterStatus').addEventListener('change', (e) => {
                state.status = e.target.value;
                state.page = 0;
                fetchAndDrawTasks();
            });
            document.getElementById('filterDuePreset').addEventListener('change', (e) => {
                state.duePreset = e.target.value;
                document.getElementById('filterDueDateWrap').classList.toggle('d-none', state.duePreset !== 'custom');
                if (state.duePreset !== 'custom') state.dueDate = '';
                state.page = 0;
                fetchAndDrawTasks();
            });
            document.getElementById('filterDueDate').addEventListener('change', (e) => {
                state.dueDate = e.target.value;
                state.page = 0;
                fetchAndDrawTasks();
            });
            document.getElementById('filterRecentDays').addEventListener('change', (e) => {
                state.recentDays = e.target.value;
                state.page = 0;
                fetchAndDrawTasks();
            });
            document.getElementById('filterSort').addEventListener('change', (e) => {
                const [by, dir] = e.target.value.split(':');
                state.sortBy = by;
                state.sortDir = dir;
                state.page = 0;
                fetchAndDrawTasks();
            });
            document.getElementById('filterOverdue').addEventListener('change', (e) => {
                state.overdueOnly = e.target.checked;
                state.page = 0;
                fetchAndDrawTasks();
            });
            document.getElementById('resetFiltersBtn').addEventListener('click', () => {
                resetFilterState(mode);
                renderTasksView(mode);
            });
        }

        await fetchAndDrawTasks();
    }

    async function fetchAndDrawTasks() {
        const listEl = document.getElementById('taskListContainer');
        const pagEl = document.getElementById('taskPagination');
        if (!listEl) return;

        let tasks = [];
        let pageData = null;

        if (state.mode === 'today') {
            tasks = await TF.api.get('/api/tasks/today');
        } else if (state.mode === 'upcoming') {
            tasks = await TF.api.get('/api/tasks/upcoming?days=14');
        } else {
            const params = buildFilterParams(true);
            pageData = await TF.api.get(`/api/tasks?${params.toString()}`);
            tasks = pageData.content;
        }

        state.currentTasks = tasks;

        if (!tasks.length) {
            listEl.innerHTML = `<div class="tf-card">${TF.emptyState({
                title: 'No matching tasks found',
                subtitle: 'Create a new task or adjust your search & filter criteria.',
                illustration: 'tasks',
                actionText: 'Create Task',
                actionId: 'emptyAddTaskBtn'
            })}</div>`;
            document.getElementById('emptyAddTaskBtn').addEventListener('click', () => openTaskModal());
            if (pagEl) pagEl.innerHTML = '';
            return;
        }

        listEl.innerHTML = tasks.map(renderTaskRowHtml).join('');
        bindTaskRowEvents(listEl);

        if (pagEl && pageData) {
            pagEl.innerHTML = `
                <span class="small text-secondary">Showing ${pageData.content.length} of ${pageData.totalElements} tasks (Page ${pageData.page + 1} of ${Math.max(1, pageData.totalPages)})</span>
                <div class="btn-group btn-group-sm">
                    <button class="btn btn-outline-secondary" id="prevPageBtn" ${pageData.page <= 0 ? 'disabled' : ''}>Previous</button>
                    <button class="btn btn-outline-secondary" id="nextPageBtn" ${pageData.last ? 'disabled' : ''}>Next</button>
                </div>
            `;
            const prevBtn = document.getElementById('prevPageBtn');
            const nextBtn = document.getElementById('nextPageBtn');
            if (prevBtn) prevBtn.addEventListener('click', () => { state.page--; fetchAndDrawTasks(); });
            if (nextBtn) nextBtn.addEventListener('click', () => { state.page++; fetchAndDrawTasks(); });
        } else if (pagEl) {
            pagEl.innerHTML = `<span class="small text-secondary">${tasks.length} task(s)</span>`;
        }
    }

    function renderTaskRowHtml(t) {
        const isDone = t.status === 'COMPLETED';
        const catBadge = t.categoryName
            ? `<span class="badge rounded-pill" style="background:${TF.esc(t.categoryColor)}20;color:${TF.esc(t.categoryColor)};"><i class="bi ${TF.esc(t.categoryIcon)} me-1"></i>${TF.esc(t.categoryName)}</span>`
            : '';
        const dueBadge = t.dueDate
            ? `<span class="badge ${t.overdue ? 'text-bg-danger' : 'text-bg-light border text-secondary'}"><i class="bi bi-calendar-event me-1"></i>${TF.formatDate(t.dueDate)}${t.dueTime ? ' ' + t.dueTime.slice(0, 5) : ''}</span>`
            : '';
        const subBadge = t.subtaskTotal > 0
            ? `<span class="badge text-bg-light border text-secondary"><i class="bi bi-list-check me-1"></i>${t.subtaskCompleted}/${t.subtaskTotal} (${t.subtaskProgressPercent}%)</span>`
            : '';
        const recBadge = t.recurrenceType && t.recurrenceType !== 'NONE'
            ? `<span class="badge rounded-pill" style="background:rgba(14,165,233,0.14);color:#0ea5e9;"><i class="bi bi-arrow-repeat me-1"></i>${t.recurrenceType}</span>`
            : '';
        const attBadge = t.attachmentCount > 0
            ? `<span class="badge text-bg-light border text-secondary"><i class="bi bi-paperclip me-1"></i>${t.attachmentCount}</span>`
            : '';

        return `
            <div class="tf-task-row" draggable="true" data-task-id="${t.id}">
                <span class="tf-drag-handle d-none d-sm-inline" title="Drag to reorder"><i class="bi bi-grip-vertical"></i></span>
                <input class="form-check-input mt-0 js-toggle-complete" type="checkbox" ${isDone ? 'checked' : ''} title="Toggle completed">
                <div class="flex-grow-1 min-w-0 js-open-detail" style="cursor:pointer;">
                    <div class="d-flex flex-wrap align-items-center gap-2">
                        <span class="fw-semibold ${isDone ? 'tf-task-title-done' : ''}">${TF.esc(t.title)}</span>
                        <span class="badge tf-prio-${t.priority}">${t.priority}</span>
                        ${catBadge}
                        ${dueBadge}
                        ${subBadge}
                        ${recBadge}
                        ${attBadge}
                    </div>
                    ${t.description ? `<div class="small text-secondary text-truncate mt-1">${TF.esc(t.description)}</div>` : ''}
                </div>
                <div class="d-flex align-items-center gap-1 flex-shrink-0">
                    <select class="form-select form-select-sm js-quick-status d-none d-md-block" style="width:130px;">
                        ${['PENDING', 'IN_PROGRESS', 'COMPLETED', 'ON_HOLD', 'CANCELLED'].map(s =>
                            `<option value="${s}" ${t.status === s ? 'selected' : ''}>${s.replace('_', ' ')}</option>`
                        ).join('')}
                    </select>
                    <button class="btn btn-sm btn-outline-secondary js-open-detail" title="Details, subtasks & attachments"><i class="bi bi-eye"></i></button>
                    <button class="btn btn-sm btn-outline-primary js-edit-task" title="Edit task"><i class="bi bi-pencil"></i></button>
                    <button class="btn btn-sm btn-outline-danger js-delete-task" title="Delete task"><i class="bi bi-trash"></i></button>
                </div>
            </div>
        `;
    }

    function bindTaskRowEvents(container) {
        container.querySelectorAll('.tf-task-row').forEach(row => {
            const taskId = Number(row.dataset.taskId);

            row.querySelector('.js-toggle-complete').addEventListener('change', async (e) => {
                const newStatus = e.target.checked ? 'COMPLETED' : 'PENDING';
                try {
                    await TF.api.patch(`/api/tasks/${taskId}/status`, { status: newStatus });
                    TF.toast(newStatus === 'COMPLETED' ? 'Task completed!' : 'Task reopened.');
                    TF.refreshBadgeCounts();
                    await fetchAndDrawTasks();
                } catch (err) {
                    TF.toast(err.message, 'danger');
                    e.target.checked = !e.target.checked;
                }
            });

            row.querySelector('.js-quick-status').addEventListener('change', async (e) => {
                try {
                    await TF.api.patch(`/api/tasks/${taskId}/status`, { status: e.target.value });
                    TF.toast('Status updated.');
                    TF.refreshBadgeCounts();
                    await fetchAndDrawTasks();
                } catch (err) {
                    TF.toast(err.message, 'danger');
                }
            });

            row.querySelectorAll('.js-open-detail').forEach(el => {
                el.addEventListener('click', () => openTaskDetail(taskId));
            });

            row.querySelector('.js-edit-task').addEventListener('click', () => {
                const task = state.currentTasks.find(t => t.id === taskId);
                if (task) openTaskModal(task);
            });

            row.querySelector('.js-delete-task').addEventListener('click', async () => {
                const task = state.currentTasks.find(t => t.id === taskId);
                const taskTitle = task ? `"${task.title}"` : 'this task';
                const ok = await TF.confirm('Delete Task', `Are you sure you want to permanently delete ${taskTitle}? This removes its subtasks, attachments, and reminders.`);
                if (!ok) return;
                try {
                    await TF.api.del(`/api/tasks/${taskId}`);
                    TF.toast('Task deleted permanently.', 'info');
                    TF.refreshBadgeCounts();
                    await fetchAndDrawTasks();
                } catch (err) {
                    TF.toast(err.message, 'danger');
                }
            });

            // Drag and drop reordering
            row.addEventListener('dragstart', () => {
                dragSourceId = taskId;
                row.classList.add('tf-dragging');
            });
            row.addEventListener('dragend', () => {
                row.classList.remove('tf-dragging');
                container.querySelectorAll('.tf-task-row').forEach(r => r.classList.remove('tf-drag-over'));
            });
            row.addEventListener('dragover', (e) => {
                e.preventDefault();
                if (dragSourceId !== taskId) row.classList.add('tf-drag-over');
            });
            row.addEventListener('dragleave', () => row.classList.remove('tf-drag-over'));
            row.addEventListener('drop', async (e) => {
                e.preventDefault();
                row.classList.remove('tf-drag-over');
                if (!dragSourceId || dragSourceId === taskId) return;
                const ids = state.currentTasks.map(t => t.id);
                const fromIdx = ids.indexOf(dragSourceId);
                const toIdx = ids.indexOf(taskId);
                if (fromIdx === -1 || toIdx === -1) return;
                ids.splice(toIdx, 0, ids.splice(fromIdx, 1)[0]);
                try {
                    await TF.api.put('/api/tasks/reorder', { orderedTaskIds: ids });
                    await fetchAndDrawTasks();
                } catch (err) {
                    TF.toast(err.message, 'danger');
                }
            });
        });
    }

    async function openTaskModal(task = null, presetDueDate = null) {
        await loadCategoriesCache();
        populateCategoryDropdown(document.getElementById('taskCategory'), false);

        document.getElementById('taskModalTitle').textContent = task ? 'Edit Task' : 'New Task';
        document.getElementById('taskFormId').value = task ? task.id : '';
        document.getElementById('taskTitle').value = task ? task.title : '';
        document.getElementById('taskDescription').value = task && task.description ? task.description : '';
        document.getElementById('taskCategory').value = task && task.categoryId ? String(task.categoryId) : '';
        document.getElementById('taskPriority').value = task ? task.priority : 'MEDIUM';
        document.getElementById('taskStatus').value = task ? task.status : 'PENDING';
        document.getElementById('taskStartDate').value = task && task.startDate ? task.startDate : '';
        document.getElementById('taskDueDate').value = task && task.dueDate ? task.dueDate : (presetDueDate || '');
        document.getElementById('taskDueTime').value = task && task.dueTime ? task.dueTime.slice(0, 5) : '';
        document.getElementById('taskReminderAt').value = task && task.reminderAt ? task.reminderAt.slice(0, 16) : '';
        document.getElementById('taskRecurrence').value = task && task.recurrenceType ? task.recurrenceType : 'NONE';
        document.getElementById('taskRecurrenceInterval').value = task && task.recurrenceInterval ? task.recurrenceInterval : 1;
        document.getElementById('taskRecurrenceEndDate').value = task && task.recurrenceEndDate ? task.recurrenceEndDate : '';
        document.getElementById('taskNotes').value = task && task.notes ? task.notes : '';

        bootstrap.Modal.getOrCreateInstance(document.getElementById('taskModal')).show();
    }

    async function openTaskDetail(taskId) {
        const [task, attachments, reminders] = await Promise.all([
            TF.api.get(`/api/tasks/${taskId}`),
            TF.api.get(`/api/tasks/${taskId}/attachments`),
            TF.api.get(`/api/reminders?taskId=${taskId}`)
        ]);

        document.getElementById('detailTaskTitle').textContent = task.title;
        document.getElementById('detailTaskMeta').innerHTML = `
            <span class="badge tf-prio-${task.priority} me-1">${task.priority}</span>
            <span class="badge text-bg-secondary me-1">${task.status.replace('_', ' ')}</span>
            ${task.dueDate ? `Due: ${TF.formatDate(task.dueDate)}` : 'No due date'}
        `;

        document.getElementById('detailEditBtn').onclick = () => {
            bootstrap.Modal.getInstance(document.getElementById('taskDetailModal')).hide();
            openTaskModal(task);
        };

        const googleCalUrl = buildGoogleCalendarUrl(task);
        const hasRec = task.recurrenceType && task.recurrenceType !== 'NONE';
        const body = document.getElementById('taskDetailBody');
        body.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3 pb-2 border-bottom">
                <div class="d-flex flex-wrap align-items-center gap-2">
                    ${hasRec ? `<span class="badge text-bg-info text-dark"><i class="bi bi-arrow-repeat me-1"></i>${task.recurrenceType} (every ${task.recurrenceInterval || 1})${task.recurrenceEndDate ? ` until ${TF.formatDate(task.recurrenceEndDate)}` : ''}</span>` : '<span class="badge text-bg-light text-secondary border">One-time Task</span>'}
                    ${hasRec ? `<button class="btn btn-sm btn-outline-warning" id="detailSkipNextBtn"><i class="bi bi-skip-forward me-1"></i>Skip Next Occurrence</button>` : ''}
                </div>
                <div class="d-flex flex-wrap gap-2">
                    <a href="${googleCalUrl}" target="_blank" rel="noopener" class="btn btn-sm btn-outline-primary"><i class="bi bi-calendar-plus me-1"></i>Add to Google Calendar</a>
                    <button class="btn btn-sm btn-outline-secondary" id="detailDownloadIcsBtn"><i class="bi bi-download me-1"></i>.ics</button>
                </div>
            </div>
            ${task.description ? `<p class="mb-2">${TF.esc(task.description)}</p>` : ''}
            ${task.notes ? `<div class="p-2 rounded bg-body-secondary small mb-3"><strong>Notes:</strong> ${TF.esc(task.notes)}</div>` : ''}

            <div class="mb-4">
                <div class="d-flex justify-content-between align-items-center mb-2">
                    <h6 class="fw-bold mb-0"><i class="bi bi-list-check me-1"></i>Subtasks (${task.subtaskCompleted}/${task.subtaskTotal})</h6>
                    <span class="small fw-semibold text-primary">${task.subtaskProgressPercent}%</span>
                </div>
                <div class="progress mb-2" style="height: 7px;">
                    <div class="progress-bar" style="width:${task.subtaskProgressPercent}%"></div>
                </div>
                <form id="addSubtaskForm" class="input-group input-group-sm mb-2">
                    <input type="text" class="form-control" id="newSubtaskTitle" placeholder="Add a subtask step..." required maxlength="200">
                    <button class="btn btn-primary" type="submit">Add</button>
                </form>
                <div id="subtasksList">
                    ${task.subtasks.length ? task.subtasks.map(s => `
                        <div class="d-flex align-items-center justify-content-between py-1 border-bottom">
                            <div class="form-check mb-0">
                                <input class="form-check-input js-subtask-toggle" type="checkbox" data-sub-id="${s.id}" ${s.completed ? 'checked' : ''}>
                                <label class="form-check-label small ${s.completed ? 'tf-task-title-done' : ''}">${TF.esc(s.title)}</label>
                            </div>
                            <button class="btn btn-sm btn-link text-danger p-0 js-subtask-del" data-sub-id="${s.id}"><i class="bi bi-x-lg"></i></button>
                        </div>
                    `).join('') : '<div class="small text-secondary">No subtasks yet.</div>'}
                </div>
            </div>

            <div class="mb-4">
                <h6 class="fw-bold mb-2"><i class="bi bi-paperclip me-1"></i>Attachments (${attachments.length})</h6>
                <form id="uploadAttachmentForm" class="input-group input-group-sm mb-2">
                    <input type="file" class="form-control" id="attachmentFileInput" required>
                    <button class="btn btn-outline-primary" type="submit">Upload</button>
                </form>
                <div id="attachmentsList">
                    ${attachments.length ? attachments.map(a => `
                        <div class="d-flex align-items-center justify-content-between py-1 border-bottom small">
                            <span><i class="bi bi-file-earmark me-1"></i>${TF.esc(a.originalFilename)} <span class="text-secondary">(${Math.max(1, Math.round(a.fileSize / 1024))} KB)</span></span>
                            <div class="d-flex gap-2">
                                <a href="/api/attachments/${a.id}/download" class="btn btn-sm btn-link p-0">Download</a>
                                <button class="btn btn-sm btn-link text-danger p-0 js-att-del" data-att-id="${a.id}"><i class="bi bi-trash"></i></button>
                            </div>
                        </div>
                    `).join('') : '<div class="small text-secondary">No attachments uploaded.</div>'}
                </div>
            </div>

            <div>
                <h6 class="fw-bold mb-2"><i class="bi bi-alarm me-1"></i>Custom Reminders (${reminders.length})</h6>
                <form id="addReminderForm" class="row g-2 mb-2">
                    <div class="col-md-5"><input type="datetime-local" class="form-control form-control-sm" id="newReminderAt" required></div>
                    <div class="col-md-5"><input type="text" class="form-control form-control-sm" id="newReminderMsg" placeholder="Reminder message (optional)"></div>
                    <div class="col-md-2 d-grid"><button class="btn btn-sm btn-outline-primary" type="submit">Add</button></div>
                </form>
                <div>
                    ${reminders.length ? reminders.map(r => `
                        <div class="d-flex align-items-center justify-content-between py-1 border-bottom small">
                            <span>${TF.formatDateTime(r.remindAt)} – ${TF.esc(r.message)} ${r.sent ? '<span class="badge text-bg-success ms-1">Sent</span>' : '<span class="badge text-bg-warning ms-1">Scheduled</span>'}</span>
                            <button class="btn btn-sm btn-link text-danger p-0 js-rem-del" data-rem-id="${r.id}"><i class="bi bi-x-lg"></i></button>
                        </div>
                    `).join('') : '<div class="small text-secondary">No reminders set for this task.</div>'}
                </div>
            </div>
        `;

        document.getElementById('addSubtaskForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await TF.api.post(`/api/tasks/${taskId}/subtasks`, {
                    title: document.getElementById('newSubtaskTitle').value.trim()
                });
                await openTaskDetail(taskId);
                TF.refreshActiveView();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        body.querySelectorAll('.js-subtask-toggle').forEach(cb => {
            cb.addEventListener('change', async () => {
                await TF.api.patch(`/api/tasks/${taskId}/subtasks/${cb.dataset.subId}/toggle`);
                await openTaskDetail(taskId);
                TF.refreshActiveView();
            });
        });

        body.querySelectorAll('.js-subtask-del').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!(await TF.confirm('Delete Subtask', 'Remove this subtask from the task?'))) return;
                await TF.api.del(`/api/tasks/${taskId}/subtasks/${btn.dataset.subId}`);
                TF.toast('Subtask removed.', 'info');
                await openTaskDetail(taskId);
                TF.refreshActiveView();
            });
        });

        document.getElementById('uploadAttachmentForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const fileInput = document.getElementById('attachmentFileInput');
            if (!fileInput.files.length) return;
            const fd = new FormData();
            fd.append('file', fileInput.files[0]);
            try {
                await TF.api.post(`/api/tasks/${taskId}/attachments`, fd);
                TF.toast('File uploaded.');
                await openTaskDetail(taskId);
                TF.refreshActiveView();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        body.querySelectorAll('.js-att-del').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!(await TF.confirm('Delete Attachment', 'Permanently delete this attached file?'))) return;
                await TF.api.del(`/api/attachments/${btn.dataset.attId}`);
                TF.toast('Attachment deleted.', 'info');
                await openTaskDetail(taskId);
                TF.refreshActiveView();
            });
        });

        document.getElementById('addReminderForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await TF.api.post('/api/reminders', {
                    taskId,
                    remindAt: document.getElementById('newReminderAt').value,
                    type: 'CUSTOM',
                    message: document.getElementById('newReminderMsg').value.trim()
                });
                TF.toast('Reminder scheduled.');
                await openTaskDetail(taskId);
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        body.querySelectorAll('.js-rem-del').forEach(btn => {
            btn.addEventListener('click', async () => {
                await TF.api.del(`/api/reminders/${btn.dataset.remId}`);
                await openTaskDetail(taskId);
            });
        });

        bootstrap.Modal.getOrCreateInstance(document.getElementById('taskDetailModal')).show();

        const skipBtn = document.getElementById('detailSkipNextBtn');
        if (skipBtn) {
            skipBtn.addEventListener('click', async () => {
                try {
                    const updated = await TF.api.post(`/api/tasks/${taskId}/skip-occurrence`);
                    TF.toast(`Skipped! Next due date moved to ${TF.formatDate(updated.dueDate)}.`, 'info');
                    await openTaskDetail(taskId);
                    TF.refreshBadgeCounts();
                    TF.refreshActiveView();
                } catch (err) {
                    TF.toast(err.message, 'danger');
                }
            });
        }

        const dlIcsBtn = document.getElementById('detailDownloadIcsBtn');
        if (dlIcsBtn) {
            dlIcsBtn.addEventListener('click', () => downloadSingleTaskIcs(taskId));
        }
    }

    function buildGoogleCalendarUrl(task) {
        const title = encodeURIComponent(task.title || 'TaskFlow Task');
        const details = encodeURIComponent([
            task.description || '',
            `Priority: ${task.priority}`,
            task.categoryName ? `Category: ${task.categoryName}` : ''
        ].filter(Boolean).join('\n'));
        let dates = '';
        if (task.dueDate) {
            const compactDate = task.dueDate.replaceAll('-', '');
            if (task.dueTime) {
                const hhmmss = task.dueTime.replaceAll(':', '').slice(0, 6).padEnd(6, '0');
                const startHr = parseInt(hhmmss.slice(0, 2), 10);
                const endHr = (startHr + 1) % 24;
                const endCompactDate = endHr === 0 ? nextIsoDate(task.dueDate).replaceAll('-', '') : compactDate;
                const endTime = String(endHr).padStart(2, '0') + hhmmss.slice(2);
                dates = `${compactDate}T${hhmmss}/${endCompactDate}T${endTime}`;
            } else {
                const nextCompact = nextIsoDate(task.dueDate).replaceAll('-', '');
                dates = `${compactDate}/${nextCompact}`;
            }
        }
        return `https://calendar.google.com/calendar/render?action=TEMPLATE&text=${title}&details=${details}${dates ? `&dates=${dates}` : ''}`;
    }

    function nextIsoDate(isoStr) {
        const d = new Date(isoStr + 'T00:00:00');
        d.setDate(d.getDate() + 1);
        return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    }

    async function downloadSingleTaskIcs(taskId) {
        try {
            const res = await TF.api.raw(`/api/calendar/tasks/${taskId}.ics`);
            const blob = await res.blob();
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = `taskflow-task-${taskId}.ics`;
            document.body.appendChild(a);
            a.click();
            a.remove();
            URL.revokeObjectURL(url);
            TF.toast('Task .ics downloaded.');
        } catch (err) {
            TF.toast(err.message, 'danger');
        }
    }

    async function openPickTemplateModal() {
        const listEl = document.getElementById('pickTemplateList');
        const dateEl = document.getElementById('pickTemplateDueDate');
        if (!dateEl.value) dateEl.value = new Date().toISOString().slice(0, 10);
        listEl.innerHTML = '<div class="text-center py-3"><div class="spinner-border spinner-border-sm text-primary"></div></div>';
        bootstrap.Modal.getOrCreateInstance(document.getElementById('pickTemplateModal')).show();

        document.getElementById('manageTemplatesFromPickBtn').onclick = () => {
            bootstrap.Modal.getInstance(document.getElementById('pickTemplateModal')).hide();
            TF.navigateTo('templates');
        };

        try {
            const templates = await TF.api.get('/api/templates');
            if (!templates.length) {
                listEl.innerHTML = '<div class="tf-empty py-3"><i class="bi bi-file-earmark-plus"></i><div class="small">No templates yet. Click "Manage Templates" to create one!</div></div>';
                return;
            }
            listEl.innerHTML = templates.map(tpl => `
                <div class="border rounded p-2 mb-2 d-flex justify-content-between align-items-center gap-2">
                    <div class="min-w-0">
                        <div class="fw-semibold small text-truncate">${TF.esc(tpl.name)}</div>
                        <div class="tf-xs text-secondary text-truncate">
                            ${TF.esc(tpl.title)} · ${tpl.priority}${(tpl.defaultSubtasks && tpl.defaultSubtasks.length) ? ` · ${tpl.defaultSubtasks.length} subtasks` : ''}
                        </div>
                    </div>
                    <button class="btn btn-sm btn-primary flex-shrink-0 js-pick-tpl" data-id="${tpl.id}">Create</button>
                </div>
            `).join('');
            listEl.querySelectorAll('.js-pick-tpl').forEach(btn => {
                btn.addEventListener('click', async () => {
                    const dueDate = dateEl.value;
                    const q = dueDate ? `?dueDate=${encodeURIComponent(dueDate)}` : '';
                    await TF.api.post(`/api/templates/${btn.dataset.id}/create-task${q}`);
                    bootstrap.Modal.getInstance(document.getElementById('pickTemplateModal')).hide();
                    TF.toast('Task created from template!');
                    TF.refreshBadgeCounts();
                    TF.refreshActiveView();
                });
            });
        } catch (err) {
            listEl.innerHTML = `<div class="alert alert-danger small">${TF.esc(err.message)}</div>`;
        }
    }

    async function exportTasks(type) {
        const params = buildFilterParams(false);
        const ext = type === 'pdf' ? 'pdf' : 'xlsx';
        try {
            const res = await TF.api.raw(`/api/tasks/export/${type}?${params.toString()}`);
            const blob = await res.blob();
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = `taskflow-tasks.${ext}`;
            document.body.appendChild(a);
            a.click();
            a.remove();
            URL.revokeObjectURL(url);
            TF.toast(`Exported tasks to ${ext.toUpperCase()}.`);
        } catch (err) {
            TF.toast(err.message, 'danger');
        }
    }

    function initTaskForm() {
        document.getElementById('taskForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('taskFormId').value;
            const catVal = document.getElementById('taskCategory').value;
            const dueTimeVal = document.getElementById('taskDueTime').value;
            const remVal = document.getElementById('taskReminderAt').value;

            const payload = {
                title: document.getElementById('taskTitle').value.trim(),
                description: document.getElementById('taskDescription').value.trim() || null,
                categoryId: catVal ? Number(catVal) : null,
                priority: document.getElementById('taskPriority').value,
                status: document.getElementById('taskStatus').value,
                startDate: document.getElementById('taskStartDate').value || null,
                dueDate: document.getElementById('taskDueDate').value || null,
                dueTime: dueTimeVal ? `${dueTimeVal}:00` : null,
                reminderAt: remVal ? `${remVal}:00` : null,
                recurrenceType: document.getElementById('taskRecurrence').value,
                recurrenceInterval: Number(document.getElementById('taskRecurrenceInterval').value || 1),
                recurrenceEndDate: document.getElementById('taskRecurrenceEndDate').value || null,
                notes: document.getElementById('taskNotes').value.trim() || null
            };

            try {
                if (id) {
                    await TF.api.put(`/api/tasks/${id}`, payload);
                    TF.toast('Task updated!');
                } else {
                    await TF.api.post('/api/tasks', payload);
                    TF.toast('Task created!');
                }
                bootstrap.Modal.getInstance(document.getElementById('taskModal')).hide();
                TF.refreshBadgeCounts();
                TF.refreshActiveView();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });
    }

    TF.tasks = {
        renderTasksView,
        openTaskModal,
        openTaskDetail,
        initTaskForm,
        loadCategoriesCache
    };
})(window.TaskFlow);
