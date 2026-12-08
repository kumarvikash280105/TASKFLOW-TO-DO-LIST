window.TaskFlow = window.TaskFlow || {};

(function (TF) {
    let charts = [];
    let calState = { mode: 'month', anchor: new Date() };
    let pomoState = {
        mode: 'WORK',
        durations: { WORK: 25, SHORT_BREAK: 5, LONG_BREAK: 15 },
        remainingSec: 25 * 60,
        running: false,
        intervalId: null,
        taskId: ''
    };
    let swState = {
        running: false,
        startedAtMs: 0,
        accumulatedMs: 0,
        intervalId: null,
        laps: [],
        taskId: ''
    };

    function clearCharts() {
        charts.forEach(c => c.destroy());
        charts = [];
    }

    function chartColors() {
        const dark = document.documentElement.getAttribute('data-bs-theme') === 'dark';
        return {
            text: dark ? '#cbd5e1' : '#475569',
            grid: dark ? 'rgba(148, 163, 184, 0.14)' : 'rgba(15, 23, 42, 0.08)'
        };
    }

    // ==================== 1. DASHBOARD ====================
    function getGreeting() {
        const hour = new Date().getHours();
        if (hour < 12) return 'Good morning';
        if (hour < 17) return 'Good afternoon';
        return 'Good evening';
    }

    function activityMeta(action) {
        switch (action) {
            case 'COMPLETED': return { icon: 'bi-check2', color: '#10b981' };
            case 'CREATED': return { icon: 'bi-plus-lg', color: '#4f46e5' };
            case 'DELETED': return { icon: 'bi-trash', color: '#ef4444' };
            case 'GOAL_ACHIEVED': return { icon: 'bi-trophy', color: '#f59e0b' };
            default: return { icon: 'bi-pencil', color: '#0ea5e9' };
        }
    }

    function daysUntilLabel(dateStr) {
        if (!dateStr) return 'No date';
        const today = new Date();
        today.setHours(0, 0, 0, 0);
        const target = new Date(dateStr + 'T00:00:00');
        const diff = Math.round((target - today) / 86400000);
        if (diff === 0) return 'Today';
        if (diff === 1) return 'Tomorrow';
        if (diff < 0) return `${Math.abs(diff)}d overdue`;
        return `In ${diff}d`;
    }

    async function renderDashboard() {
        clearCharts();
        const [summary, analytics, todayTasks, upcomingTasks, activities] = await Promise.all([
            TF.api.get('/api/dashboard/summary'),
            TF.api.get('/api/analytics/overview'),
            TF.api.get('/api/dashboard/today'),
            TF.api.get('/api/dashboard/upcoming'),
            TF.api.get('/api/dashboard/activities')
        ]);

        const user = TF.getCurrentUser ? TF.getCurrentUser() : null;
        const firstName = user && user.fullName ? user.fullName.split(' ')[0] : 'there';
        const todayLabel = new Date().toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' });
        const container = document.getElementById('viewContainer');

        container.innerHTML = `
            <!-- Hero Command Banner -->
            <div class="tf-hero-card mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                    <div>
                        <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
                            <span class="tf-hero-pill tf-pill-date"><i class="bi bi-calendar3"></i>${TF.esc(todayLabel)}</span>
                            <span class="tf-hero-pill tf-pill-streak"><i class="bi bi-fire"></i>${summary.productivityStreakDays} day streak</span>
                            <span class="tf-hero-pill tf-pill-rate"><i class="bi bi-graph-up-arrow"></i>${summary.completionPercentage}% completion</span>
                        </div>
                        <h2 class="h4 fw-bold mb-1">${getGreeting()}, ${TF.esc(firstName)}</h2>
                        ${summary.motivationalQuote
                            ? `<div class="tf-hero-quote"><i class="bi bi-stars text-primary"></i><span>"${TF.esc(summary.motivationalQuote)}"</span></div>`
                            : `<p class="text-secondary small mb-0">Here is your live workspace performance and schedule overview.</p>`}
                    </div>
                    <div class="d-flex flex-wrap gap-2">
                        <button class="btn btn-primary btn-sm fw-semibold px-3 py-2" id="heroNewTaskBtn"><i class="bi bi-plus-lg me-1"></i>New Task</button>
                        <button class="btn btn-outline-secondary btn-sm fw-medium px-3 py-2" id="heroPomoBtn"><i class="bi bi-stopwatch me-1"></i>Focus Timer</button>
                        <button class="btn btn-outline-secondary btn-sm fw-medium px-3 py-2" id="heroAnalyticsBtn"><i class="bi bi-bar-chart-line me-1"></i>Analytics</button>
                    </div>
                </div>
            </div>

            <!-- Executive KPI Cards -->
            <div class="row g-3 mb-3">
                ${kpiCard('Total Tasks', summary.totalTasks, 'All workspace items', 'bi-collection', '#4f46e5', 'all')}
                ${kpiCard('Completed', summary.completedTasks, `${summary.completionPercentage}% completion rate`, 'bi-check2-circle', '#10b981', 'completed')}
                ${kpiCard('Pending', summary.pendingTasks, 'Queued to start', 'bi-hourglass-split', '#f59e0b', 'pending')}
                ${kpiCard('In Progress', summary.inProgressTasks, 'Active right now', 'bi-lightning-charge', '#0ea5e9', 'in_progress')}
                ${kpiCard('Overdue', summary.overdueTasks, summary.overdueTasks > 0 ? 'Needs immediate attention' : 'All on schedule', 'bi-exclamation-triangle', '#ef4444', 'overdue')}
            </div>

            <!-- 7-Day Velocity + Daily Focus & Distribution -->
            <div class="row g-3 mb-3">
                <div class="col-lg-8">
                    <div class="tf-card h-100 d-flex flex-column">
                        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                            <div>
                                <h6 class="fw-bold mb-0">7-Day Productivity Velocity</h6>
                                <div class="tf-xs text-secondary">Tasks created vs. completed across the past week</div>
                            </div>
                            <button class="btn btn-sm btn-outline-primary" data-jump="analytics">Full Analytics</button>
                        </div>
                        <div class="flex-grow-1 position-relative mb-3" style="min-height:210px;">
                            <canvas id="dashVelocityChart"></canvas>
                        </div>
                        <div class="row g-2">
                            <div class="col-4">
                                <div class="tf-metric-tile">
                                    <div class="tf-xs text-secondary">Weekly Completed</div>
                                    <div class="h5 fw-bold tf-kpi-num mb-0">${summary.weeklyCompletedTasks}</div>
                                </div>
                            </div>
                            <div class="col-4">
                                <div class="tf-metric-tile">
                                    <div class="tf-xs text-secondary">Monthly Completed</div>
                                    <div class="h5 fw-bold tf-kpi-num mb-0">${summary.monthlyCompletedTasks}</div>
                                </div>
                            </div>
                            <div class="col-4">
                                <div class="tf-metric-tile">
                                    <div class="tf-xs text-secondary">Weekly Focus</div>
                                    <div class="h5 fw-bold tf-kpi-num mb-0">${analytics.totalFocusMinutesThisWeek}m</div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>

                <div class="col-lg-4">
                    <div class="tf-card h-100 d-flex flex-column justify-content-between gap-3">
                        <div>
                            <div class="d-flex justify-content-between align-items-center mb-2">
                                <h6 class="fw-bold mb-0">Daily Focus Goal</h6>
                                <button class="btn btn-sm btn-link p-0 text-decoration-none" id="dashManageGoalBtn">Adjust</button>
                            </div>
                            <div class="d-flex justify-content-between small mb-1">
                                <span class="text-secondary">${summary.dailyGoalCompleted} of ${summary.dailyGoalTarget} tasks</span>
                                <span class="fw-bold ${summary.dailyGoalAchieved ? 'text-success' : 'text-primary'}">${summary.dailyGoalProgressPercent}%</span>
                            </div>
                            <div class="progress" style="height:10px;border-radius:999px;">
                                <div class="progress-bar ${summary.dailyGoalAchieved ? 'bg-success' : ''}" style="width:${summary.dailyGoalProgressPercent}%;border-radius:999px;"></div>
                            </div>
                            <div class="tf-xs text-secondary mt-1">
                                ${summary.dailyGoalAchieved ? '<i class="bi bi-check-circle-fill text-success me-1"></i>Daily target achieved!' : 'Complete today\'s target to extend your streak.'}
                            </div>
                        </div>
                        <hr class="my-0 border-secondary-subtle">
                        <div class="flex-grow-1 d-flex flex-column">
                            <h6 class="fw-bold mb-2">Workload Breakdown</h6>
                            <div class="flex-grow-1 position-relative" style="min-height:175px;">
                                <canvas id="dashOverviewChart"></canvas>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Actionable Operational Feed -->
            <div class="row g-3">
                <div class="col-lg-4">
                    <div class="tf-card h-100">
                        <div class="d-flex justify-content-between align-items-center mb-3">
                            <div>
                                <h6 class="fw-bold mb-0">Today's Focus</h6>
                                <div class="tf-xs text-secondary">${todayTasks.length} scheduled today</div>
                            </div>
                            <button class="btn btn-sm btn-link p-0 text-decoration-none" data-jump="today">View all</button>
                        </div>
                        ${todayTasks.length ? todayTasks.slice(0, 6).map(t => miniTaskRow(t, false)).join('') : `
                            <div class="tf-empty py-4">
                                <i class="bi bi-sun"></i>
                                <div class="small fw-medium mb-2">Clear schedule for today</div>
                                <button class="btn btn-sm btn-outline-primary" id="dashAddTodayBtn"><i class="bi bi-plus-lg me-1"></i>Schedule Task</button>
                            </div>
                        `}
                    </div>
                </div>

                <div class="col-lg-4">
                    <div class="tf-card h-100">
                        <div class="d-flex justify-content-between align-items-center mb-3">
                            <div>
                                <h6 class="fw-bold mb-0">Upcoming Deadlines</h6>
                                <div class="tf-xs text-secondary">Next 14 days</div>
                            </div>
                            <button class="btn btn-sm btn-link p-0 text-decoration-none" data-jump="upcoming">View all</button>
                        </div>
                        ${upcomingTasks.length ? upcomingTasks.slice(0, 6).map(t => miniTaskRow(t, true)).join('') : '<div class="tf-empty py-4"><i class="bi bi-calendar2-check"></i><div class="small">No upcoming deadlines.</div></div>'}
                    </div>
                </div>

                <div class="col-lg-4">
                    <div class="tf-card h-100">
                        <div class="d-flex justify-content-between align-items-center mb-3">
                            <div>
                                <h6 class="fw-bold mb-0">Recent Activities</h6>
                                <div class="tf-xs text-secondary">Workspace audit feed</div>
                            </div>
                            ${activities.length ? `<button class="btn btn-sm btn-outline-danger py-0 px-2 tf-xs" id="clearActivitiesBtn"><i class="bi bi-trash me-1"></i>Clear All</button>` : ''}
                        </div>
                        ${activities.length ? activities.slice(0, 7).map(a => {
                            const meta = activityMeta(a.action);
                            return `
                            <div class="tf-feed-item d-flex align-items-start justify-content-between gap-2 border-bottom">
                                <div class="d-flex align-items-start gap-2 min-w-0">
                                    <span class="tf-activity-dot mt-1" style="background:${meta.color}18;color:${meta.color};">
                                        <i class="bi ${meta.icon}"></i>
                                    </span>
                                    <div class="min-w-0">
                                        <div class="small">${TF.esc(a.description)}</div>
                                        <div class="tf-xs text-secondary">${TF.formatDateTime(a.createdAt)}</div>
                                    </div>
                                </div>
                                <button class="btn btn-sm btn-link text-danger p-0 flex-shrink-0 js-del-activity" data-id="${a.id}" title="Delete activity">
                                    <i class="bi bi-x-lg"></i>
                                </button>
                            </div>`;
                        }).join('') : '<div class="tf-empty py-4"><i class="bi bi-activity"></i><div class="small">No recent activity yet.</div></div>'}
                    </div>
                </div>
            </div>
        `;

        document.getElementById('heroNewTaskBtn').addEventListener('click', () => TF.tasks.openTaskModal());
        document.getElementById('heroPomoBtn').addEventListener('click', () => TF.navigateTo('pomodoro'));
        document.getElementById('heroAnalyticsBtn').addEventListener('click', () => TF.navigateTo('analytics'));
        document.getElementById('dashManageGoalBtn').addEventListener('click', () => TF.navigateTo('goals'));
        const addTodayBtn = document.getElementById('dashAddTodayBtn');
        if (addTodayBtn) {
            addTodayBtn.addEventListener('click', () => TF.tasks.openTaskModal(null, new Date().toISOString().slice(0, 10)));
        }

        container.querySelectorAll('.tf-kpi-card[data-kpi]').forEach(card => {
            card.addEventListener('click', () => {
                const target = card.dataset.kpi;
                if (target === 'all') TF.navigateTo('tasks', { resetFilters: true });
                else if (target === 'completed') TF.navigateTo('completed');
                else if (target === 'pending') TF.navigateTo('tasks', { resetFilters: true, status: 'PENDING' });
                else if (target === 'in_progress') TF.navigateTo('tasks', { resetFilters: true, status: 'IN_PROGRESS' });
                else if (target === 'overdue') TF.navigateTo('tasks', { resetFilters: true, overdueOnly: true });
            });
        });

        container.querySelectorAll('[data-jump]').forEach(b => b.addEventListener('click', () => TF.navigateTo(b.dataset.jump)));
        container.querySelectorAll('.js-dash-toggle').forEach(cb => {
            cb.addEventListener('change', async () => {
                await TF.api.patch(`/api/tasks/${cb.dataset.taskId}/status`, { status: cb.checked ? 'COMPLETED' : 'PENDING' });
                TF.toast(cb.checked ? 'Task completed!' : 'Task reopened.');
                TF.refreshBadgeCounts();
                renderDashboard();
            });
        });
        container.querySelectorAll('.js-dash-detail').forEach(el => {
            el.addEventListener('click', () => TF.tasks.openTaskDetail(Number(el.dataset.taskId)));
        });

        const clearActBtn = document.getElementById('clearActivitiesBtn');
        if (clearActBtn) {
            clearActBtn.addEventListener('click', async () => {
                if (await TF.confirm('Clear Recent Activities', 'Delete all recent activity logs?', 'Clear All', 'btn-danger')) {
                    try {
                        const res = await TF.api.del('/api/dashboard/activities');
                        TF.toast(res.message, 'info');
                        renderDashboard();
                    } catch (err) {
                        TF.toast(err.message, 'danger');
                    }
                }
            });
        }

        container.querySelectorAll('.js-del-activity').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await TF.api.del(`/api/dashboard/activities/${btn.dataset.id}`);
                    TF.toast('Activity removed.', 'info');
                    renderDashboard();
                } catch (err) {
                    TF.toast(err.message, 'danger');
                }
            });
        });

        const colors = chartColors();
        const velCtx = document.getElementById('dashVelocityChart');
        if (velCtx) {
            charts.push(new Chart(velCtx, {
                type: 'bar',
                data: {
                    labels: analytics.dailySeries.map(p => p.label),
                    datasets: [
                        {
                            label: 'Completed',
                            data: analytics.dailySeries.map(p => p.completedCount),
                            backgroundColor: '#10b981',
                            borderRadius: 6,
                            barPercentage: 0.55
                        },
                        {
                            label: 'Created',
                            data: analytics.dailySeries.map(p => p.createdCount),
                            backgroundColor: '#6366f1',
                            borderRadius: 6,
                            barPercentage: 0.55
                        }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { position: 'top', align: 'end', labels: { color: colors.text, boxWidth: 10, usePointStyle: true } } },
                    scales: {
                        x: { ticks: { color: colors.text }, grid: { display: false } },
                        y: { beginAtZero: true, ticks: { precision: 0, color: colors.text }, grid: { color: colors.grid } }
                    }
                }
            }));
        }

        const ctx = document.getElementById('dashOverviewChart');
        if (ctx) {
            charts.push(new Chart(ctx, {
                type: 'doughnut',
                data: {
                    labels: ['Completed', 'Pending', 'In Progress', 'On Hold'],
                    datasets: [{
                        data: [summary.completedTasks, summary.pendingTasks, summary.inProgressTasks, summary.onHoldTasks],
                        backgroundColor: ['#10b981', '#f59e0b', '#0ea5e9', '#94a3b8'],
                        borderWidth: 0
                    }]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    cutout: '66%',
                    plugins: { legend: { position: 'bottom', labels: { color: colors.text, boxWidth: 10, usePointStyle: true, padding: 12 } } }
                }
            }));
        }
    }

    function kpiCard(label, val, sub, icon, color, kpiKey) {
        return `
            <div class="col-6 col-md-4 col-xl">
                <div class="tf-kpi-card d-flex align-items-center justify-content-between" style="--kpi-accent:${color};" data-kpi="${kpiKey}" title="Click to filter tasks">
                    <div class="min-w-0">
                        <div class="tf-xs text-secondary fw-semibold text-uppercase">${label}</div>
                        <div class="h3 fw-bold tf-kpi-num mb-0 mt-1">${val}</div>
                        <div class="tf-xs text-secondary text-truncate mt-1">${TF.esc(sub)}</div>
                    </div>
                    <div class="tf-stat-icon" style="background:${color}18;color:${color};">
                        <i class="bi ${icon}"></i>
                    </div>
                </div>
            </div>
        `;
    }

    function statCard(label, val, icon, color) {
        return `
            <div class="col-6 col-md-4 col-xl">
                <div class="tf-stat-card d-flex align-items-center justify-content-between">
                    <div>
                        <div class="tf-xs text-secondary fw-medium">${label}</div>
                        <div class="h4 fw-bold mb-0 mt-1">${val}</div>
                    </div>
                    <div class="tf-stat-icon" style="background:${color}18;color:${color};">
                        <i class="bi ${icon}"></i>
                    </div>
                </div>
            </div>
        `;
    }

    function miniTaskRow(t, showCountdown = false) {
        const done = t.status === 'COMPLETED';
        const subInfo = showCountdown
            ? daysUntilLabel(t.dueDate)
            : (t.dueTime ? `Due at ${t.dueTime.slice(0, 5)}` : 'Scheduled today');
        return `
            <div class="tf-feed-item d-flex align-items-center justify-content-between border-bottom">
                <div class="d-flex align-items-center gap-2 min-w-0">
                    <input class="form-check-input mt-0 js-dash-toggle" type="checkbox" data-task-id="${t.id}" ${done ? 'checked' : ''}>
                    <div class="min-w-0 js-dash-detail" data-task-id="${t.id}" style="cursor:pointer;">
                        <div class="small fw-semibold text-truncate ${done ? 'tf-task-title-done' : ''}">${TF.esc(t.title)}</div>
                        <div class="tf-xs text-secondary d-flex align-items-center gap-2">
                            ${t.categoryName ? `<span style="color:${TF.esc(t.categoryColor)}">● ${TF.esc(t.categoryName)}</span>` : ''}
                            <span>${TF.esc(subInfo)}</span>
                        </div>
                    </div>
                </div>
                <span class="badge tf-prio-${t.priority} ms-2">${t.priority}</span>
            </div>
        `;
    }

    // ==================== 2. CATEGORIES ====================
    let pendingDeleteCatId = null;

    async function renderCategories() {
        const categories = await TF.api.get('/api/categories');
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex justify-content-between align-items-center mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Categories</h2>
                    <p class="text-secondary small mb-0">Organize tasks with color-coded categories and filter directly.</p>
                </div>
                <button class="btn btn-primary btn-sm fw-semibold" id="addCategoryBtn"><i class="bi bi-plus-lg me-1"></i>New Category</button>
            </div>
            <div class="row g-3">
                ${categories.map(c => `
                    <div class="col-md-6 col-xl-4">
                        <div class="tf-card h-100 d-flex flex-column justify-content-between">
                            <div>
                                <div class="d-flex align-items-center justify-content-between mb-2">
                                    <div class="d-flex align-items-center gap-2">
                                        <span class="tf-stat-icon" style="background:${TF.esc(c.color)}20;color:${TF.esc(c.color)};">
                                            <i class="bi ${TF.esc(c.icon)}"></i>
                                        </span>
                                        <div>
                                            <div class="fw-bold">${TF.esc(c.name)}</div>
                                            <div class="tf-xs text-secondary">${c.completedTaskCount}/${c.taskCount} tasks completed</div>
                                        </div>
                                    </div>
                                    <div class="btn-group btn-group-sm">
                                        <button class="btn btn-outline-secondary js-edit-cat" data-id="${c.id}"><i class="bi bi-pencil"></i></button>
                                        <button class="btn btn-outline-danger js-del-cat" data-id="${c.id}"><i class="bi bi-trash"></i></button>
                                    </div>
                                </div>
                                ${c.description ? `<p class="small text-secondary mb-3">${TF.esc(c.description)}</p>` : ''}
                            </div>
                            <button class="btn btn-sm btn-outline-primary w-100 js-filter-cat" data-id="${c.id}">
                                <i class="bi bi-funnel me-1"></i>View Tasks (${c.taskCount})
                            </button>
                        </div>
                    </div>
                `).join('')}
            </div>
        `;

        document.getElementById('addCategoryBtn').addEventListener('click', () => openCategoryModal(null));
        container.querySelectorAll('.js-edit-cat').forEach(btn => {
            btn.addEventListener('click', () => {
                const cat = categories.find(c => c.id === Number(btn.dataset.id));
                if (cat) openCategoryModal(cat);
            });
        });
        container.querySelectorAll('.js-del-cat').forEach(btn => {
            btn.addEventListener('click', async () => {
                const cat = categories.find(c => c.id === Number(btn.dataset.id));
                if (!cat) return;
                if (cat.taskCount === 0) {
                    const ok = await TF.confirm('Delete Category', `Delete empty category "${cat.name}"?`);
                    if (!ok) return;
                    await TF.api.del(`/api/categories/${cat.id}?mode=PREVENT`);
                    TF.toast('Category deleted.', 'info');
                    renderCategories();
                } else {
                    openDeleteCategoryModal(cat, categories);
                }
            });
        });
        container.querySelectorAll('.js-filter-cat').forEach(btn => {
            btn.addEventListener('click', () => {
                TF.navigateTo('tasks', { categoryId: btn.dataset.id, page: 0, resetStatus: true });
            });
        });
    }

    function openCategoryModal(cat) {
        document.getElementById('categoryModalTitle').textContent = cat ? 'Edit Category' : 'New Category';
        document.getElementById('catFormId').value = cat ? cat.id : '';
        document.getElementById('catName').value = cat ? cat.name : '';
        document.getElementById('catColor').value = cat ? cat.color : '#6366f1';
        document.getElementById('catIcon').value = cat ? cat.icon : 'bi-folder';
        document.getElementById('catDescription').value = cat && cat.description ? cat.description : '';
        bootstrap.Modal.getOrCreateInstance(document.getElementById('categoryModal')).show();
    }

    function openDeleteCategoryModal(cat, allCats) {
        pendingDeleteCatId = cat.id;
        document.getElementById('deleteCatPrompt').textContent =
            `Category "${cat.name}" currently contains ${cat.taskCount} task(s). Choose how to handle them:`;
        const targetSelect = document.getElementById('deleteCatTarget');
        const others = allCats.filter(c => c.id !== cat.id);
        targetSelect.innerHTML = others.map(c => `<option value="${c.id}">${TF.esc(c.name)}</option>`).join('');
        const modeSelect = document.getElementById('deleteCatMode');
        modeSelect.value = others.length ? 'MOVE' : 'UNASSIGN';
        document.getElementById('deleteCatTargetWrap').classList.toggle('d-none', modeSelect.value !== 'MOVE');
        bootstrap.Modal.getOrCreateInstance(document.getElementById('deleteCategoryModal')).show();
    }

    // ==================== 3. CALENDAR ====================
    async function renderCalendar() {
        const anchor = new Date(calState.anchor);
        let startDate, endDate, titleLabel;

        if (calState.mode === 'month') {
            const first = new Date(anchor.getFullYear(), anchor.getMonth(), 1);
            const last = new Date(anchor.getFullYear(), anchor.getMonth() + 1, 0);
            startDate = new Date(first);
            startDate.setDate(first.getDate() - first.getDay());
            endDate = new Date(last);
            endDate.setDate(last.getDate() + (6 - last.getDay()));
            titleLabel = anchor.toLocaleDateString(undefined, { month: 'long', year: 'numeric' });
        } else if (calState.mode === 'week') {
            startDate = new Date(anchor);
            startDate.setDate(anchor.getDate() - anchor.getDay());
            endDate = new Date(startDate);
            endDate.setDate(startDate.getDate() + 6);
            titleLabel = `${startDate.toLocaleDateString(undefined, { month: 'short', day: 'numeric' })} – ${endDate.toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' })}`;
        } else {
            startDate = new Date(anchor);
            endDate = new Date(anchor);
            titleLabel = anchor.toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' });
        }

        const iso = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
        const tasks = await TF.api.get(`/api/tasks/calendar?startDate=${iso(startDate)}&endDate=${iso(endDate)}`);
        const byDate = {};
        tasks.forEach(t => {
            if (!t.dueDate) return;
            byDate[t.dueDate] = byDate[t.dueDate] || [];
            byDate[t.dueDate].push(t);
        });

        const todayIso = iso(new Date());
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div class="d-flex align-items-center gap-2">
                    <div class="btn-group btn-group-sm">
                        <button class="btn btn-outline-secondary" id="calPrevBtn"><i class="bi bi-chevron-left"></i></button>
                        <button class="btn btn-outline-secondary" id="calTodayBtn">Today</button>
                        <button class="btn btn-outline-secondary" id="calNextBtn"><i class="bi bi-chevron-right"></i></button>
                    </div>
                    <h2 class="h5 fw-bold mb-0 ms-2">${TF.esc(titleLabel)}</h2>
                </div>
                <div class="btn-group btn-group-sm">
                    <button class="btn ${calState.mode === 'month' ? 'btn-primary' : 'btn-outline-primary'}" data-cal-mode="month">Month</button>
                    <button class="btn ${calState.mode === 'week' ? 'btn-primary' : 'btn-outline-primary'}" data-cal-mode="week">Week</button>
                    <button class="btn ${calState.mode === 'day' ? 'btn-primary' : 'btn-outline-primary'}" data-cal-mode="day">Day</button>
                </div>
            </div>

            <div class="tf-card mb-3">
                <div id="calendarGridContainer"></div>
            </div>
            <div class="tf-card" id="calendarDayPanel"></div>
        `;

        const gridEl = document.getElementById('calendarGridContainer');
        if (calState.mode === 'day') {
            const dStr = iso(anchor);
            const dayTasks = byDate[dStr] || [];
            gridEl.innerHTML = `
                <div class="d-flex justify-content-between align-items-center mb-3">
                    <span class="fw-semibold">${dayTasks.length} task(s) scheduled</span>
                    <button class="btn btn-sm btn-primary" id="calAddOnDayBtn"><i class="bi bi-plus-lg me-1"></i>New Task on ${dStr}</button>
                </div>
                ${dayTasks.length ? dayTasks.map(t => `
                    <div class="d-flex justify-content-between align-items-center py-2 border-bottom">
                        <div>
                            <span class="fw-semibold ${t.status === 'COMPLETED' ? 'tf-task-title-done' : ''}">${TF.esc(t.title)}</span>
                            <span class="badge tf-prio-${t.priority} ms-2">${t.priority}</span>
                            ${t.overdue ? '<span class="badge text-bg-danger ms-1">OVERDUE</span>' : ''}
                        </div>
                        <button class="btn btn-sm btn-outline-secondary js-cal-task" data-id="${t.id}">Open</button>
                    </div>
                `).join('') : '<div class="tf-empty py-3"><i class="bi bi-calendar-x"></i><div class="small">No tasks scheduled for this date.</div></div>'}
            `;
            document.getElementById('calAddOnDayBtn').addEventListener('click', () => TF.tasks.openTaskModal(null, dStr));
            gridEl.querySelectorAll('.js-cal-task').forEach(b => b.addEventListener('click', () => TF.tasks.openTaskDetail(Number(b.dataset.id))));
            document.getElementById('calendarDayPanel').classList.add('d-none');
        } else {
            const weekdays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
            let html = '<div class="tf-cal-grid">' + weekdays.map(w => `<div class="tf-cal-weekday">${w}</div>`).join('');
            const cursor = new Date(startDate);
            while (cursor <= endDate) {
                const dStr = iso(cursor);
                const outside = calState.mode === 'month' && cursor.getMonth() !== anchor.getMonth();
                const isToday = dStr === todayIso;
                const dayTasks = byDate[dStr] || [];
                html += `
                    <div class="tf-cal-cell ${outside ? 'tf-cal-outside' : ''} ${isToday ? 'tf-cal-today' : ''}" data-date="${dStr}">
                        <div class="d-flex justify-content-between align-items-center">
                            <span class="small fw-semibold">${cursor.getDate()}</span>
                            ${dayTasks.length ? `<span class="badge rounded-pill text-bg-secondary">${dayTasks.length}</span>` : ''}
                        </div>
                        ${dayTasks.slice(0, 3).map(t => `
                            <div class="tf-cal-pill ${t.overdue ? 'text-bg-danger' : 'tf-prio-' + t.priority}">${TF.esc(t.title)}</div>
                        `).join('')}
                        ${dayTasks.length > 3 ? `<div class="tf-xs text-secondary">+${dayTasks.length - 3} more</div>` : ''}
                    </div>
                `;
                cursor.setDate(cursor.getDate() + 1);
            }
            html += '</div>';
            gridEl.innerHTML = html;

            const showDatePanel = (dStr) => {
                const dayTasks = byDate[dStr] || [];
                const panel = document.getElementById('calendarDayPanel');
                panel.innerHTML = `
                    <div class="d-flex justify-content-between align-items-center mb-2">
                        <h6 class="fw-bold mb-0">Tasks for ${TF.formatDate(dStr)}</h6>
                        <button class="btn btn-sm btn-primary" id="panelAddTaskBtn"><i class="bi bi-plus-lg me-1"></i>Add Task</button>
                    </div>
                    ${dayTasks.length ? dayTasks.map(t => `
                        <div class="d-flex justify-content-between align-items-center py-2 border-bottom small">
                            <div>
                                <span class="fw-semibold ${t.status === 'COMPLETED' ? 'tf-task-title-done' : ''}">${TF.esc(t.title)}</span>
                                <span class="badge tf-prio-${t.priority} ms-1">${t.priority}</span>
                                ${t.overdue ? '<span class="badge text-bg-danger ms-1">Overdue</span>' : ''}
                            </div>
                            <button class="btn btn-sm btn-outline-secondary js-panel-open" data-id="${t.id}">Details</button>
                        </div>
                    `).join('') : '<div class="small text-secondary">No tasks scheduled on this date.</div>'}
                `;
                document.getElementById('panelAddTaskBtn').addEventListener('click', () => TF.tasks.openTaskModal(null, dStr));
                panel.querySelectorAll('.js-panel-open').forEach(b => b.addEventListener('click', () => TF.tasks.openTaskDetail(Number(b.dataset.id))));
            };

            gridEl.querySelectorAll('.tf-cal-cell').forEach(cell => {
                cell.addEventListener('click', () => showDatePanel(cell.dataset.date));
            });
            showDatePanel(iso(anchor));
        }

        document.getElementById('calPrevBtn').addEventListener('click', () => {
            if (calState.mode === 'month') calState.anchor.setMonth(calState.anchor.getMonth() - 1);
            else if (calState.mode === 'week') calState.anchor.setDate(calState.anchor.getDate() - 7);
            else calState.anchor.setDate(calState.anchor.getDate() - 1);
            renderCalendar();
        });
        document.getElementById('calNextBtn').addEventListener('click', () => {
            if (calState.mode === 'month') calState.anchor.setMonth(calState.anchor.getMonth() + 1);
            else if (calState.mode === 'week') calState.anchor.setDate(calState.anchor.getDate() + 7);
            else calState.anchor.setDate(calState.anchor.getDate() + 1);
            renderCalendar();
        });
        document.getElementById('calTodayBtn').addEventListener('click', () => {
            calState.anchor = new Date();
            renderCalendar();
        });
        container.querySelectorAll('[data-cal-mode]').forEach(b => {
            b.addEventListener('click', () => {
                calState.mode = b.dataset.calMode;
                renderCalendar();
            });
        });
    }

    // ==================== 4. PERSONAL NOTES ====================
    let noteSearch = '';
    async function renderNotes() {
        const notes = await TF.api.get(`/api/notes${noteSearch ? '?query=' + encodeURIComponent(noteSearch) : ''}`);
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Personal Notes</h2>
                    <p class="text-secondary small mb-0">Capture ideas, meeting summaries, and task-linked notes.</p>
                </div>
                <div class="d-flex gap-2">
                    <input type="text" id="noteSearchInput" class="form-control form-control-sm" placeholder="Search notes..." value="${TF.esc(noteSearch)}" style="width:200px;">
                    <button class="btn btn-primary btn-sm fw-semibold" id="addNoteBtn"><i class="bi bi-plus-lg me-1"></i>New Note</button>
                </div>
            </div>
            <div class="row g-3">
                ${notes.length ? notes.map(n => {
                    const isDefaultColor = !n.color || n.color.toLowerCase() === '#ffffff';
                    return `
                    <div class="col-md-6 col-xl-4">
                        <div class="tf-note-card ${isDefaultColor ? 'tf-note-default' : ''}" style="background-color:${TF.esc(n.color || '#ffffff')};">
                            <div class="d-flex justify-content-between align-items-start gap-2 mb-2">
                                <h6 class="fw-bold mb-0">${TF.esc(n.title)}</h6>
                                <div class="btn-group btn-group-sm flex-shrink-0">
                                    <button class="btn btn-sm btn-light border js-pin-note" data-id="${n.id}" title="${n.pinned ? 'Unpin' : 'Pin'}">
                                        <i class="bi ${n.pinned ? 'bi-pin-fill text-primary' : 'bi-pin'}"></i>
                                    </button>
                                    <button class="btn btn-sm btn-light border js-edit-note" data-id="${n.id}"><i class="bi bi-pencil"></i></button>
                                    <button class="btn btn-sm btn-light border text-danger js-del-note" data-id="${n.id}"><i class="bi bi-trash"></i></button>
                                </div>
                            </div>
                            <p class="small flex-grow-1 mb-2" style="white-space:pre-wrap;">${TF.esc(n.content)}</p>
                            <div class="d-flex justify-content-between align-items-center tf-xs opacity-75 pt-2 border-top">
                                <span>${n.taskTitle ? `<i class="bi bi-link-45deg"></i> ${TF.esc(n.taskTitle)}` : 'Standalone Note'}</span>
                                <span>${TF.formatDate(n.updatedAt)}</span>
                            </div>
                        </div>
                    </div>`;
                }).join('') : '<div class="col-12"><div class="tf-card tf-empty"><i class="bi bi-journal-text"></i><div class="fw-semibold">No notes yet</div><p class="small mb-0">Click "New Note" to jot down your first note.</p></div></div>'}
            </div>
        `;

        let timer = null;
        document.getElementById('noteSearchInput').addEventListener('input', (e) => {
            clearTimeout(timer);
            timer = setTimeout(() => { noteSearch = e.target.value; renderNotes(); }, 250);
        });
        document.getElementById('addNoteBtn').addEventListener('click', () => openNoteModal(null));
        container.querySelectorAll('.js-pin-note').forEach(b => b.addEventListener('click', async () => {
            await TF.api.patch(`/api/notes/${b.dataset.id}/pin`);
            renderNotes();
        }));
        container.querySelectorAll('.js-edit-note').forEach(b => b.addEventListener('click', () => {
            const note = notes.find(n => n.id === Number(b.dataset.id));
            if (note) openNoteModal(note);
        }));
        container.querySelectorAll('.js-del-note').forEach(b => b.addEventListener('click', async () => {
            if (await TF.confirm('Delete Note', 'Delete this note permanently?')) {
                await TF.api.del(`/api/notes/${b.dataset.id}`);
                TF.toast('Note deleted.', 'info');
                renderNotes();
            }
        }));
    }

    async function openNoteModal(note) {
        const tasksPage = await TF.api.get('/api/tasks?page=0&size=50');
        const sel = document.getElementById('noteTaskId');
        sel.innerHTML = '<option value="">None</option>' +
            tasksPage.content.map(t => `<option value="${t.id}">${TF.esc(t.title)}</option>`).join('');

        document.getElementById('noteModalTitle').textContent = note ? 'Edit Note' : 'New Note';
        document.getElementById('noteFormId').value = note ? note.id : '';
        document.getElementById('noteTitle').value = note ? note.title : '';
        document.getElementById('noteContent').value = note ? note.content : '';
        document.getElementById('noteColor').value = note && note.color ? note.color : '#ffffff';
        document.getElementById('notePinned').checked = note ? note.pinned : false;
        sel.value = note && note.taskId ? String(note.taskId) : '';
        bootstrap.Modal.getOrCreateInstance(document.getElementById('noteModal')).show();
    }

    // ==================== 5. ANALYTICS ====================
    async function renderAnalytics() {
        clearCharts();
        const data = await TF.api.get('/api/analytics/overview');
        const colors = chartColors();
        const container = document.getElementById('viewContainer');

        container.innerHTML = `
            <div class="mb-3">
                <h2 class="h5 fw-bold mb-0">Productivity Analytics</h2>
                <p class="text-secondary small mb-0">Real-time insights computed from your database activity.</p>
            </div>
            <div class="row g-3 mb-3">
                ${statCard('Productivity Rate', data.productivityPercentage + '%', 'bi-graph-up-arrow', '#4f46e5')}
                ${statCard('Most Productive Day', data.mostProductiveDay, 'bi-award', '#10b981')}
                ${statCard('Current Streak', data.currentStreakDays + ' days', 'bi-fire', '#f59e0b')}
                ${statCard('Weekly Focus Time', data.totalFocusMinutesThisWeek + ' min', 'bi-stopwatch', '#0ea5e9')}
            </div>

            <div class="row g-3">
                <div class="col-lg-6">
                    <div class="tf-card"><h6 class="fw-bold mb-3">Daily Task Completion (Last 7 Days)</h6><div style="height:240px;"><canvas id="anDailyChart"></canvas></div></div>
                </div>
                <div class="col-lg-6">
                    <div class="tf-card"><h6 class="fw-bold mb-3">Weekly Productivity (Last 6 Weeks)</h6><div style="height:240px;"><canvas id="anWeeklyChart"></canvas></div></div>
                </div>
                <div class="col-lg-6">
                    <div class="tf-card"><h6 class="fw-bold mb-3">Monthly Productivity (Last 6 Months)</h6><div style="height:240px;"><canvas id="anMonthlyChart"></canvas></div></div>
                </div>
                <div class="col-lg-6">
                    <div class="tf-card"><h6 class="fw-bold mb-3">Completed vs Pending Tasks</h6><div style="height:240px;"><canvas id="anStatusChart"></canvas></div></div>
                </div>
                <div class="col-lg-6">
                    <div class="tf-card"><h6 class="fw-bold mb-3">Category-wise Distribution</h6><div style="height:240px;"><canvas id="anCategoryChart"></canvas></div></div>
                </div>
                <div class="col-lg-6">
                    <div class="tf-card"><h6 class="fw-bold mb-3">Priority-wise Distribution</h6><div style="height:240px;"><canvas id="anPriorityChart"></canvas></div></div>
                </div>
            </div>
        `;

        const makeSeriesChart = (id, series, type = 'bar') => {
            charts.push(new Chart(document.getElementById(id), {
                type,
                data: {
                    labels: series.map(p => p.label),
                    datasets: [
                        { label: 'Completed', data: series.map(p => p.completedCount), backgroundColor: '#10b981', borderColor: '#10b981', tension: 0.3 },
                        { label: 'Created', data: series.map(p => p.createdCount), backgroundColor: '#6366f1', borderColor: '#6366f1', tension: 0.3 }
                    ]
                },
                options: {
                    responsive: true,
                    maintainAspectRatio: false,
                    plugins: { legend: { labels: { color: colors.text } } },
                    scales: {
                        x: { ticks: { color: colors.text }, grid: { color: colors.grid } },
                        y: { beginAtZero: true, ticks: { precision: 0, color: colors.text }, grid: { color: colors.grid } }
                    }
                }
            }));
        };

        makeSeriesChart('anDailyChart', data.dailySeries, 'bar');
        makeSeriesChart('anWeeklyChart', data.weeklySeries, 'line');
        makeSeriesChart('anMonthlyChart', data.monthlySeries, 'bar');

        charts.push(new Chart(document.getElementById('anStatusChart'), {
            type: 'doughnut',
            data: {
                labels: ['Completed', 'Pending', 'In Progress', 'Overdue'],
                datasets: [{
                    data: [data.completedTasks, data.pendingTasks, data.inProgressTasks, data.overdueTasks],
                    backgroundColor: ['#10b981', '#f59e0b', '#0ea5e9', '#ef4444'],
                    borderWidth: 0
                }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom', labels: { color: colors.text } } } }
        }));

        charts.push(new Chart(document.getElementById('anCategoryChart'), {
            type: 'doughnut',
            data: {
                labels: data.categoryDistribution.map(c => c.categoryName),
                datasets: [{
                    data: data.categoryDistribution.map(c => c.totalTasks),
                    backgroundColor: data.categoryDistribution.map(c => c.color || '#6366f1'),
                    borderWidth: 0
                }]
            },
            options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom', labels: { color: colors.text } } } }
        }));

        charts.push(new Chart(document.getElementById('anPriorityChart'), {
            type: 'bar',
            data: {
                labels: data.priorityDistribution.map(p => p.priority),
                datasets: [
                    { label: 'Total', data: data.priorityDistribution.map(p => p.totalTasks), backgroundColor: '#6366f1' },
                    { label: 'Completed', data: data.priorityDistribution.map(p => p.completedTasks), backgroundColor: '#10b981' }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { labels: { color: colors.text } } },
                scales: {
                    x: { ticks: { color: colors.text }, grid: { color: colors.grid } },
                    y: { beginAtZero: true, ticks: { precision: 0, color: colors.text }, grid: { color: colors.grid } }
                }
            }
        }));
    }

    // ==================== 6. DAILY GOALS ====================
    async function renderDailyGoals() {
        const [todayGoal, history] = await Promise.all([
            TF.api.get('/api/goals/today'),
            TF.api.get('/api/goals/history')
        ]);
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="mb-3">
                <h2 class="h5 fw-bold mb-0">Daily Goals</h2>
                <p class="text-secondary small mb-0">Set daily completion targets and track your consistency.</p>
            </div>
            <div class="row g-3">
                <div class="col-lg-5">
                    <div class="tf-card">
                        <h6 class="fw-bold mb-3">Today's Target (${TF.formatDate(todayGoal.goalDate)})</h6>
                        <div class="alert ${todayGoal.achieved ? 'alert-success' : 'alert-primary'} py-2 small">
                            <i class="bi ${todayGoal.achieved ? 'bi-trophy-fill' : 'bi-bullseye'} me-1"></i>
                            ${TF.esc(todayGoal.statusMessage)}
                        </div>
                        <div class="d-flex justify-content-between small mb-1">
                            <span>Completed: <strong>${todayGoal.completedCount}</strong> / ${todayGoal.targetCount}</span>
                            <span class="fw-bold">${todayGoal.progressPercentage}%</span>
                        </div>
                        <div class="progress mb-4" style="height:12px;">
                            <div class="progress-bar ${todayGoal.achieved ? 'bg-success' : ''}" style="width:${todayGoal.progressPercentage}%"></div>
                        </div>
                        <form id="goalTargetForm" class="d-flex gap-2 align-items-end">
                            <div class="flex-grow-1">
                                <label class="form-label small fw-medium" for="goalTargetInput">Daily Task Target</label>
                                <input type="number" class="form-control" id="goalTargetInput" min="1" max="100" value="${todayGoal.targetCount}" required>
                            </div>
                            <button type="submit" class="btn btn-primary fw-semibold">Update Target</button>
                        </form>
                    </div>
                </div>
                <div class="col-lg-7">
                    <div class="tf-card">
                        <h6 class="fw-bold mb-3">Goal History (Last 30 Days)</h6>
                        <div class="table-responsive">
                            <table class="table table-sm align-middle mb-0">
                                <thead><tr><th>Date</th><th>Completed</th><th>Target</th><th>Progress</th><th>Status</th></tr></thead>
                                <tbody>
                                    ${history.map(g => `
                                        <tr>
                                            <td>${TF.formatDate(g.goalDate)}</td>
                                            <td>${g.completedCount}</td>
                                            <td>${g.targetCount}</td>
                                            <td>${g.progressPercentage}%</td>
                                            <td>${g.achieved ? '<span class="badge text-bg-success">Achieved</span>' : '<span class="badge text-bg-secondary">In Progress</span>'}</td>
                                        </tr>
                                    `).join('')}
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>
        `;

        document.getElementById('goalTargetForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await TF.api.put('/api/goals/today', {
                    targetCount: Number(document.getElementById('goalTargetInput').value)
                });
                TF.toast('Daily goal updated!');
                renderDailyGoals();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });
    }

    // ==================== 7. POMODORO TIMER ====================
    async function renderPomodoro() {
        const [summary, prefs, tasksPage] = await Promise.all([
            TF.api.get('/api/pomodoro/summary'),
            TF.api.get('/api/profile/preferences'),
            TF.api.get('/api/tasks?page=0&size=50')
        ]);

        if (!pomoState.running && pomoState.remainingSec === pomoState.durations[pomoState.mode] * 60) {
            pomoState.durations.WORK = prefs.pomodoroWorkMinutes || 25;
            pomoState.durations.SHORT_BREAK = prefs.pomodoroShortBreakMinutes || 5;
            pomoState.durations.LONG_BREAK = prefs.pomodoroLongBreakMinutes || 15;
            pomoState.remainingSec = pomoState.durations[pomoState.mode] * 60;
        }

        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="mb-3">
                <h2 class="h5 fw-bold mb-0">Pomodoro Focus Timer</h2>
                <p class="text-secondary small mb-0">Stay focused in timed intervals and track completed focus sessions.</p>
            </div>
            <div class="row g-3">
                <div class="col-lg-5">
                    <div class="tf-card text-center">
                        <div class="btn-group btn-group-sm mb-3">
                            <button class="btn ${pomoState.mode === 'WORK' ? 'btn-primary' : 'btn-outline-primary'} js-pomo-mode" data-mode="WORK">Work (${pomoState.durations.WORK}m)</button>
                            <button class="btn ${pomoState.mode === 'SHORT_BREAK' ? 'btn-primary' : 'btn-outline-primary'} js-pomo-mode" data-mode="SHORT_BREAK">Short Break (${pomoState.durations.SHORT_BREAK}m)</button>
                            <button class="btn ${pomoState.mode === 'LONG_BREAK' ? 'btn-primary' : 'btn-outline-primary'} js-pomo-mode" data-mode="LONG_BREAK">Long Break (${pomoState.durations.LONG_BREAK}m)</button>
                        </div>

                        <div class="tf-pomo-circle my-3">
                            <svg width="220" height="220" viewBox="0 0 220 220">
                                <circle cx="110" cy="110" r="96" stroke="var(--tf-border)" stroke-width="10" fill="none"></circle>
                                <circle id="pomoRing" cx="110" cy="110" r="96" stroke="var(--tf-primary)" stroke-width="10" fill="none"
                                    stroke-linecap="round" transform="rotate(-90 110 110)" stroke-dasharray="603.19" stroke-dashoffset="0"></circle>
                            </svg>
                            <div class="tf-pomo-time">
                                <div class="display-5 fw-bold" id="pomoClock">25:00</div>
                                <div class="tf-xs text-secondary fw-semibold" id="pomoModeLabel">WORK SESSION</div>
                            </div>
                        </div>

                        <div class="mb-3 text-start">
                            <label class="form-label tf-xs fw-semibold text-secondary mb-1">Focus Task (Optional)</label>
                            <select class="form-select form-select-sm" id="pomoTaskSelect">
                                <option value="">General Focus Session</option>
                                ${tasksPage.content.filter(t => t.status !== 'COMPLETED').map(t =>
                                    `<option value="${t.id}" ${pomoState.taskId === String(t.id) ? 'selected' : ''}>${TF.esc(t.title)}</option>`
                                ).join('')}
                            </select>
                        </div>

                        <div class="d-flex justify-content-center gap-2 mb-3">
                            <button class="btn btn-primary fw-semibold px-4" id="pomoStartPauseBtn">${pomoState.running ? 'Pause' : 'Start'}</button>
                            <button class="btn btn-outline-secondary" id="pomoResetBtn">Reset</button>
                            <button class="btn btn-outline-success" id="pomoCompleteNowBtn" title="Log completed session now"><i class="bi bi-check2"></i> Log</button>
                        </div>

                        <div class="row g-2 text-start pt-2 border-top">
                            <div class="col-4">
                                <label class="form-label tf-xs text-secondary mb-1">Work (m)</label>
                                <input type="number" class="form-control form-control-sm" id="pomoCustomWork" min="1" max="120" value="${pomoState.durations.WORK}">
                            </div>
                            <div class="col-4">
                                <label class="form-label tf-xs text-secondary mb-1">Short (m)</label>
                                <input type="number" class="form-control form-control-sm" id="pomoCustomShort" min="1" max="60" value="${pomoState.durations.SHORT_BREAK}">
                            </div>
                            <div class="col-4">
                                <label class="form-label tf-xs text-secondary mb-1">Long (m)</label>
                                <input type="number" class="form-control form-control-sm" id="pomoCustomLong" min="1" max="90" value="${pomoState.durations.LONG_BREAK}">
                            </div>
                        </div>
                    </div>
                </div>

                <div class="col-lg-7">
                    <div class="row g-3 mb-3">
                        ${statCard("Today's Focus Sessions", summary.todayWorkSessions, 'bi-lightning', '#4f46e5')}
                        ${statCard("Today's Focus Minutes", summary.todayFocusMinutes + 'm', 'bi-clock-history', '#10b981')}
                        ${statCard('Total Work Sessions', summary.totalWorkSessions, 'bi-trophy', '#f59e0b')}
                    </div>
                    <div class="tf-card">
                        <div class="d-flex justify-content-between align-items-center mb-3">
                            <h6 class="fw-bold mb-0">Recent Focus Sessions</h6>
                            ${summary.recentSessions.length ? `<button class="btn btn-sm btn-outline-danger" id="pomoClearHistoryBtn"><i class="bi bi-arrow-counterclockwise me-1"></i>Reset History</button>` : ''}
                        </div>
                        ${summary.recentSessions.length ? `
                        <div class="table-responsive">
                            <table class="table table-sm align-middle mb-0">
                                <thead><tr><th>Type</th><th>Task</th><th>Duration</th><th>Ended</th><th class="text-end">Action</th></tr></thead>
                                <tbody>
                                    ${summary.recentSessions.map(s => `
                                        <tr>
                                            <td><span class="badge ${s.sessionType === 'WORK' ? 'text-bg-primary' : 'text-bg-success'}">${s.sessionType.replace('_', ' ')}</span></td>
                                            <td>${s.taskTitle ? TF.esc(s.taskTitle) : '<span class="text-secondary">General</span>'}</td>
                                            <td>${s.durationMinutes} min</td>
                                            <td class="small text-secondary">${TF.formatDateTime(s.endedAt || s.startedAt)}</td>
                                            <td class="text-end"><button class="btn btn-sm btn-link text-danger p-0 js-del-pomo" data-id="${s.id}" title="Delete session"><i class="bi bi-trash"></i></button></td>
                                        </tr>
                                    `).join('')}
                                </tbody>
                            </table>
                        </div>` : '<div class="tf-empty py-4"><i class="bi bi-stopwatch"></i><div class="small">Complete a focus session to see your history here.</div></div>'}
                    </div>
                </div>
            </div>
        `;

        const updateClockUI = () => {
            const clock = document.getElementById('pomoClock');
            const ring = document.getElementById('pomoRing');
            const label = document.getElementById('pomoModeLabel');
            if (!clock || !ring) return;
            const mins = Math.floor(pomoState.remainingSec / 60);
            const secs = pomoState.remainingSec % 60;
            clock.textContent = `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
            label.textContent = pomoState.mode.replace('_', ' ') + ' SESSION';
            const total = pomoState.durations[pomoState.mode] * 60;
            const circumference = 2 * Math.PI * 96;
            const progress = total > 0 ? (total - pomoState.remainingSec) / total : 0;
            ring.style.strokeDashoffset = String(circumference * (1 - progress));
        };

        const finishSession = async () => {
            clearInterval(pomoState.intervalId);
            pomoState.intervalId = null;
            pomoState.running = false;
            try {
                await TF.api.post('/api/pomodoro/sessions', {
                    taskId: pomoState.taskId ? Number(pomoState.taskId) : null,
                    sessionType: pomoState.mode,
                    durationMinutes: pomoState.durations[pomoState.mode],
                    completed: true
                });
                TF.toast(`${pomoState.mode.replace('_', ' ')} session completed & logged!`);
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
            pomoState.remainingSec = pomoState.durations[pomoState.mode] * 60;
            if (TF.getCurrentView() === 'pomodoro') renderPomodoro();
        };

        document.getElementById('pomoTaskSelect').addEventListener('change', (e) => {
            pomoState.taskId = e.target.value;
        });

        container.querySelectorAll('.js-pomo-mode').forEach(btn => {
            btn.addEventListener('click', () => {
                clearInterval(pomoState.intervalId);
                pomoState.intervalId = null;
                pomoState.running = false;
                pomoState.mode = btn.dataset.mode;
                pomoState.remainingSec = pomoState.durations[pomoState.mode] * 60;
                renderPomodoro();
            });
        });

        document.getElementById('pomoStartPauseBtn').addEventListener('click', () => {
            if (pomoState.running) {
                clearInterval(pomoState.intervalId);
                pomoState.intervalId = null;
                pomoState.running = false;
                document.getElementById('pomoStartPauseBtn').textContent = 'Resume';
            } else {
                pomoState.running = true;
                document.getElementById('pomoStartPauseBtn').textContent = 'Pause';
                pomoState.intervalId = setInterval(() => {
                    pomoState.remainingSec--;
                    updateClockUI();
                    if (pomoState.remainingSec <= 0) {
                        finishSession();
                    }
                }, 1000);
            }
        });

        document.getElementById('pomoResetBtn').addEventListener('click', () => {
            clearInterval(pomoState.intervalId);
            pomoState.intervalId = null;
            pomoState.running = false;
            pomoState.remainingSec = pomoState.durations[pomoState.mode] * 60;
            document.getElementById('pomoStartPauseBtn').textContent = 'Start';
            updateClockUI();
        });

        document.getElementById('pomoCompleteNowBtn').addEventListener('click', finishSession);

        const clearHistoryBtn = document.getElementById('pomoClearHistoryBtn');
        if (clearHistoryBtn) {
            clearHistoryBtn.addEventListener('click', async () => {
                if (await TF.confirm('Reset Focus Sessions', 'Clear all recorded Pomodoro focus sessions and reset session stats?', 'Reset', 'btn-danger')) {
                    try {
                        const res = await TF.api.del('/api/pomodoro/sessions');
                        TF.toast(res.message, 'info');
                        renderPomodoro();
                    } catch (err) {
                        TF.toast(err.message, 'danger');
                    }
                }
            });
        }

        container.querySelectorAll('.js-del-pomo').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await TF.api.del(`/api/pomodoro/sessions/${btn.dataset.id}`);
                    TF.toast('Session removed.', 'info');
                    renderPomodoro();
                } catch (err) {
                    TF.toast(err.message, 'danger');
                }
            });
        });

        const applyCustomDurations = () => {
            pomoState.durations.WORK = Math.max(1, Number(document.getElementById('pomoCustomWork').value || 25));
            pomoState.durations.SHORT_BREAK = Math.max(1, Number(document.getElementById('pomoCustomShort').value || 5));
            pomoState.durations.LONG_BREAK = Math.max(1, Number(document.getElementById('pomoCustomLong').value || 15));
            if (!pomoState.running) {
                pomoState.remainingSec = pomoState.durations[pomoState.mode] * 60;
                updateClockUI();
            }
        };
        ['pomoCustomWork', 'pomoCustomShort', 'pomoCustomLong'].forEach(id => {
            document.getElementById(id).addEventListener('change', applyCustomDurations);
        });

        updateClockUI();
    }

    // ==================== 8. NOTIFICATIONS ====================
    let notifUnreadOnly = false;
    async function renderNotifications() {
        const list = await TF.api.get(`/api/notifications?unreadOnly=${notifUnreadOnly}`);
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Notifications</h2>
                    <p class="text-secondary small mb-0">Reminders, upcoming deadlines, overdue alerts, and milestones.</p>
                </div>
                <div class="d-flex gap-2">
                    <div class="btn-group btn-group-sm">
                        <button class="btn ${!notifUnreadOnly ? 'btn-primary' : 'btn-outline-primary'}" id="notifAllBtn">All</button>
                        <button class="btn ${notifUnreadOnly ? 'btn-primary' : 'btn-outline-primary'}" id="notifUnreadBtn">Unread</button>
                    </div>
                    <button class="btn btn-outline-secondary btn-sm" id="markAllReadBtn"><i class="bi bi-check2-all me-1"></i>Mark All Read</button>
                </div>
            </div>
            <div class="tf-card">
                ${list.length ? list.map(n => `
                    <div class="d-flex justify-content-between align-items-start py-2 border-bottom ${n.read ? 'opacity-75' : ''}">
                        <div class="d-flex gap-2">
                            <i class="bi ${n.type === 'OVERDUE' ? 'bi-exclamation-circle text-danger' : n.type === 'GOAL' ? 'bi-trophy text-success' : 'bi-bell text-primary'} mt-1"></i>
                            <div>
                                <div class="fw-semibold small">${TF.esc(n.title)} ${!n.read ? '<span class="badge text-bg-primary ms-1">New</span>' : ''}</div>
                                <div class="small text-secondary">${TF.esc(n.message)}</div>
                                <div class="tf-xs text-secondary">${TF.formatDateTime(n.createdAt)}</div>
                            </div>
                        </div>
                        <div class="d-flex gap-1 flex-shrink-0">
                            ${!n.read ? `<button class="btn btn-sm btn-outline-primary js-read-notif" data-id="${n.id}">Read</button>` : ''}
                            <button class="btn btn-sm btn-outline-danger js-del-notif" data-id="${n.id}"><i class="bi bi-trash"></i></button>
                        </div>
                    </div>
                `).join('') : '<div class="tf-empty py-4"><i class="bi bi-bell-slash"></i><div class="small">No notifications to display.</div></div>'}
            </div>
        `;

        document.getElementById('notifAllBtn').addEventListener('click', () => { notifUnreadOnly = false; renderNotifications(); });
        document.getElementById('notifUnreadBtn').addEventListener('click', () => { notifUnreadOnly = true; renderNotifications(); });
        document.getElementById('markAllReadBtn').addEventListener('click', async () => {
            await TF.api.patch('/api/notifications/read-all');
            TF.toast('All notifications marked as read.');
            TF.refreshBadgeCounts();
            renderNotifications();
        });
        container.querySelectorAll('.js-read-notif').forEach(b => b.addEventListener('click', async () => {
            await TF.api.patch(`/api/notifications/${b.dataset.id}/read`);
            TF.refreshBadgeCounts();
            renderNotifications();
        }));
        container.querySelectorAll('.js-del-notif').forEach(b => b.addEventListener('click', async () => {
            await TF.api.del(`/api/notifications/${b.dataset.id}`);
            TF.refreshBadgeCounts();
            renderNotifications();
        }));
    }

    // ==================== 9. PROFILE ====================
    async function renderProfile() {
        const profile = await TF.api.get('/api/profile');
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="mb-3">
                <h2 class="h5 fw-bold mb-0">My Profile</h2>
                <p class="text-secondary small mb-0">Manage your account details and password security.</p>
            </div>
            <div class="row g-3">
                <div class="col-lg-6">
                    <form id="profileUpdateForm" class="tf-card">
                        <h6 class="fw-bold mb-3">Profile Details</h6>
                        <div class="mb-2">
                            <label class="form-label small fw-medium">Username</label>
                            <input type="text" class="form-control" value="${TF.esc(profile.username)}" disabled>
                        </div>
                        <div class="mb-2">
                            <label class="form-label small fw-medium" for="profFullName">Full Name</label>
                            <input type="text" class="form-control" id="profFullName" value="${TF.esc(profile.fullName)}" required>
                        </div>
                        <div class="mb-2">
                            <label class="form-label small fw-medium" for="profEmail">Email</label>
                            <input type="email" class="form-control" id="profEmail" value="${TF.esc(profile.email)}" required>
                        </div>
                        <div class="mb-2">
                            <label class="form-label small fw-medium" for="profBio">Bio</label>
                            <textarea class="form-control" id="profBio" rows="2">${TF.esc(profile.bio || '')}</textarea>
                        </div>
                        <div class="mb-3">
                            <label class="form-label small fw-medium" for="profTimezone">Timezone</label>
                            <input type="text" class="form-control" id="profTimezone" value="${TF.esc(profile.timezone)}">
                        </div>
                        <button type="submit" class="btn btn-primary fw-semibold">Save Profile</button>
                    </form>
                </div>
                <div class="col-lg-6">
                    <form id="changePasswordForm" class="tf-card">
                        <h6 class="fw-bold mb-3">Change Password</h6>
                        <div class="mb-2">
                            <label class="form-label small fw-medium" for="curPassword">Current Password</label>
                            <input type="password" class="form-control" id="curPassword" required>
                        </div>
                        <div class="mb-3">
                            <label class="form-label small fw-medium" for="newPassword">New Password (min 8 chars)</label>
                            <input type="password" class="form-control" id="newPassword" required minlength="8">
                        </div>
                        <button type="submit" class="btn btn-outline-primary fw-semibold">Update Password</button>
                    </form>
                </div>
            </div>
        `;

        document.getElementById('profileUpdateForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const updated = await TF.api.put('/api/profile', {
                    fullName: document.getElementById('profFullName').value.trim(),
                    email: document.getElementById('profEmail').value.trim(),
                    bio: document.getElementById('profBio').value.trim(),
                    timezone: document.getElementById('profTimezone').value.trim()
                });
                TF.updateUserSidebar(updated);
                TF.toast('Profile updated!');
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('changePasswordForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const res = await TF.api.put('/api/profile/password', {
                    currentPassword: document.getElementById('curPassword').value,
                    newPassword: document.getElementById('newPassword').value
                });
                e.target.reset();
                TF.toast(res.message);
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });
    }

    // ==================== 10. SETTINGS ====================
    async function renderSettings() {
        const pref = await TF.api.get('/api/profile/preferences');
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="mb-3">
                <h2 class="h5 fw-bold mb-0">Settings &amp; Preferences</h2>
                <p class="text-secondary small mb-0">Customize appearance, reminders, daily goals, and Pomodoro defaults.</p>
            </div>
            <form id="settingsForm" class="tf-card" style="max-width:720px;">
                <div class="row g-3">
                    <div class="col-md-6">
                        <label class="form-label small fw-medium" for="setTheme">Theme</label>
                        <select class="form-select" id="setTheme">
                            <option value="LIGHT" ${pref.theme === 'LIGHT' ? 'selected' : ''}>Light Mode</option>
                            <option value="DARK" ${pref.theme === 'DARK' ? 'selected' : ''}>Dark Mode</option>
                        </select>
                    </div>
                    <div class="col-md-6">
                        <label class="form-label small fw-medium" for="setDefaultView">Default Landing View</label>
                        <select class="form-select" id="setDefaultView">
                            <option value="dashboard" ${pref.defaultView === 'dashboard' ? 'selected' : ''}>Dashboard</option>
                            <option value="tasks" ${pref.defaultView === 'tasks' ? 'selected' : ''}>My Tasks</option>
                            <option value="today" ${pref.defaultView === 'today' ? 'selected' : ''}>Today's Tasks</option>
                            <option value="calendar" ${pref.defaultView === 'calendar' ? 'selected' : ''}>Calendar</option>
                        </select>
                    </div>
                    <div class="col-md-3">
                        <label class="form-label small fw-medium" for="setDailyGoal">Default Daily Goal</label>
                        <input type="number" class="form-control" id="setDailyGoal" min="1" max="100" value="${pref.defaultDailyGoal}">
                    </div>
                    <div class="col-md-3">
                        <label class="form-label small fw-medium" for="setWorkMin">Pomodoro Work (m)</label>
                        <input type="number" class="form-control" id="setWorkMin" min="1" max="120" value="${pref.pomodoroWorkMinutes}">
                    </div>
                    <div class="col-md-3">
                        <label class="form-label small fw-medium" for="setShortMin">Short Break (m)</label>
                        <input type="number" class="form-control" id="setShortMin" min="1" max="60" value="${pref.pomodoroShortBreakMinutes}">
                    </div>
                    <div class="col-md-3">
                        <label class="form-label small fw-medium" for="setLongMin">Long Break (m)</label>
                        <input type="number" class="form-control" id="setLongMin" min="1" max="90" value="${pref.pomodoroLongBreakMinutes}">
                    </div>
                    <div class="col-12">
                        <div class="form-check form-switch mb-2">
                            <input class="form-check-input" type="checkbox" id="setInAppRem" ${pref.inAppRemindersEnabled ? 'checked' : ''}>
                            <label class="form-check-label small" for="setInAppRem">Enable In-App Reminder Notifications</label>
                        </div>
                        <div class="form-check form-switch mb-2">
                            <input class="form-check-input" type="checkbox" id="setEmailRem" ${pref.emailRemindersEnabled ? 'checked' : ''}>
                            <label class="form-check-label small" for="setEmailRem">Enable Email Reminder Notifications</label>
                        </div>
                        <div class="form-check form-switch">
                            <input class="form-check-input" type="checkbox" id="setQuotes" ${pref.motivationalQuotesEnabled ? 'checked' : ''}>
                            <label class="form-check-label small" for="setQuotes">Show Daily Motivational Quotes on Dashboard</label>
                        </div>
                    </div>
                </div>
                <div class="mt-4">
                    <button type="submit" class="btn btn-primary fw-semibold">Save Preferences</button>
                </div>
            </form>
        `;

        document.getElementById('settingsForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const updated = await TF.api.put('/api/profile/preferences', {
                    theme: document.getElementById('setTheme').value,
                    defaultView: document.getElementById('setDefaultView').value,
                    defaultDailyGoal: Number(document.getElementById('setDailyGoal').value),
                    pomodoroWorkMinutes: Number(document.getElementById('setWorkMin').value),
                    pomodoroShortBreakMinutes: Number(document.getElementById('setShortMin').value),
                    pomodoroLongBreakMinutes: Number(document.getElementById('setLongMin').value),
                    inAppRemindersEnabled: document.getElementById('setInAppRem').checked,
                    emailRemindersEnabled: document.getElementById('setEmailRem').checked,
                    motivationalQuotesEnabled: document.getElementById('setQuotes').checked
                });
                TF.applyTheme(updated.theme);
                TF.toast('Preferences saved!');
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });
    }

    function initSharedModals() {
        document.getElementById('categoryForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('catFormId').value;
            const payload = {
                name: document.getElementById('catName').value.trim(),
                color: document.getElementById('catColor').value,
                icon: document.getElementById('catIcon').value,
                description: document.getElementById('catDescription').value.trim() || null
            };
            try {
                if (id) await TF.api.put(`/api/categories/${id}`, payload);
                else await TF.api.post('/api/categories', payload);
                bootstrap.Modal.getInstance(document.getElementById('categoryModal')).hide();
                TF.toast(id ? 'Category updated!' : 'Category created!');
                TF.refreshActiveView();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('deleteCatMode').addEventListener('change', (e) => {
            document.getElementById('deleteCatTargetWrap').classList.toggle('d-none', e.target.value !== 'MOVE');
        });

        document.getElementById('confirmDeleteCatBtn').addEventListener('click', async () => {
            const mode = document.getElementById('deleteCatMode').value;
            const targetId = document.getElementById('deleteCatTarget').value;
            const qs = new URLSearchParams({ mode });
            if (mode === 'MOVE' && targetId) qs.set('targetCategoryId', targetId);
            try {
                await TF.api.del(`/api/categories/${pendingDeleteCatId}?${qs.toString()}`);
                bootstrap.Modal.getInstance(document.getElementById('deleteCategoryModal')).hide();
                TF.toast('Category deleted.', 'info');
                renderCategories();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('noteForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('noteFormId').value;
            const taskIdVal = document.getElementById('noteTaskId').value;
            const payload = {
                title: document.getElementById('noteTitle').value.trim(),
                content: document.getElementById('noteContent').value,
                color: document.getElementById('noteColor').value,
                pinned: document.getElementById('notePinned').checked,
                taskId: taskIdVal ? Number(taskIdVal) : null
            };
            try {
                if (id) await TF.api.put(`/api/notes/${id}`, payload);
                else await TF.api.post('/api/notes', payload);
                bootstrap.Modal.getInstance(document.getElementById('noteModal')).hide();
                TF.toast(id ? 'Note updated!' : 'Note created!');
                renderNotes();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });
    }

    // ==================== 7B. STOPWATCH ====================
    function formatStopwatchMs(ms) {
        const totalCs = Math.floor(Math.max(0, ms) / 10);
        const cs = totalCs % 100;
        const totalSec = Math.floor(totalCs / 100);
        const sec = totalSec % 60;
        const totalMin = Math.floor(totalSec / 60);
        const min = totalMin % 60;
        const hrs = Math.floor(totalMin / 60);
        return {
            main: `${String(hrs).padStart(2, '0')}:${String(min).padStart(2, '0')}:${String(sec).padStart(2, '0')}`,
            cs: `.${String(cs).padStart(2, '0')}`
        };
    }

    function formatDurationHuman(totalSec) {
        const sec = Math.max(0, Number(totalSec) || 0);
        const hrs = Math.floor(sec / 3600);
        const mins = Math.floor((sec % 3600) / 60);
        const rem = sec % 60;
        if (hrs > 0) return `${hrs}h ${mins}m ${rem}s`;
        if (mins > 0) return `${mins}m ${rem}s`;
        return `${rem}s`;
    }

    function currentStopwatchMs() {
        return swState.running ? swState.accumulatedMs + (Date.now() - swState.startedAtMs) : swState.accumulatedMs;
    }

    async function renderStopwatch() {
        const [summary, tasksPage] = await Promise.all([
            TF.api.get('/api/stopwatch/summary'),
            TF.api.get('/api/tasks?page=0&size=50')
        ]);

        const container = document.getElementById('viewContainer');
        const initial = formatStopwatchMs(currentStopwatchMs());
        const statusLabel = swState.running ? 'RUNNING' : (swState.accumulatedMs > 0 ? 'PAUSED' : 'READY');
        const statusBadge = swState.running ? 'text-bg-success' : (swState.accumulatedMs > 0 ? 'text-bg-warning text-dark' : 'text-bg-secondary');

        container.innerHTML = `
            <div class="mb-3">
                <h2 class="h5 fw-bold mb-0">Productivity Stopwatch</h2>
                <p class="text-secondary small mb-0">Track exact open-ended work time, record laps, and save sessions to your log.</p>
            </div>
            <div class="row g-3">
                <div class="col-lg-5">
                    <div class="tf-card text-center">
                        <div class="d-flex justify-content-between align-items-center mb-3">
                            <span class="tf-xs fw-semibold text-secondary text-uppercase">Elapsed Time</span>
                            <span class="badge rounded-pill ${statusBadge}" id="swStatusBadge">${statusLabel}</span>
                        </div>
                        <div class="tf-sw-display my-3">
                            <span id="swClockMain">${initial.main}</span><span class="tf-sw-cs" id="swClockCs">${initial.cs}</span>
                        </div>
                        <div class="mb-3 text-start">
                            <label class="form-label tf-xs fw-semibold text-secondary mb-1">Task (Optional)</label>
                            <select class="form-select form-select-sm" id="swTaskSelect">
                                <option value="">General Stopwatch Session</option>
                                ${tasksPage.content.filter(t => t.status !== 'COMPLETED').map(t =>
                                    `<option value="${t.id}" ${swState.taskId === String(t.id) ? 'selected' : ''}>${TF.esc(t.title)}</option>`
                                ).join('')}
                            </select>
                        </div>
                        <div class="d-flex flex-wrap justify-content-center gap-2 mb-3">
                            <button class="btn btn-primary fw-semibold px-4" id="swStartPauseBtn">
                                ${swState.running ? '<i class="bi bi-pause-fill me-1"></i>Pause' : (swState.accumulatedMs > 0 ? '<i class="bi bi-play-fill me-1"></i>Resume' : '<i class="bi bi-play-fill me-1"></i>Start')}
                            </button>
                            <button class="btn btn-outline-secondary" id="swLapBtn" ${swState.running ? '' : 'disabled'}>
                                <i class="bi bi-flag me-1"></i>Lap
                            </button>
                            <button class="btn btn-outline-secondary" id="swResetBtn">
                                <i class="bi bi-arrow-counterclockwise me-1"></i>Reset
                            </button>
                            <button class="btn btn-outline-success" id="swSaveBtn">
                                <i class="bi bi-check2-circle me-1"></i>Save
                            </button>
                        </div>
                    </div>

                    <div class="tf-card mt-3">
                        <div class="d-flex justify-content-between align-items-center mb-2">
                            <h6 class="fw-bold mb-0">Laps (${swState.laps.length})</h6>
                        </div>
                        <div id="swLapsContainer">
                            ${renderLapsHtml()}
                        </div>
                    </div>
                </div>

                <div class="col-lg-7">
                    <div class="row g-3 mb-3">
                        ${statCard("Today's Sessions", summary.todaySessions, 'bi-alarm', '#4f46e5')}
                        ${statCard("Today's Tracked", formatDurationHuman(summary.todaySeconds), 'bi-clock-history', '#10b981')}
                        ${statCard('Total Tracked', formatDurationHuman(summary.totalSeconds), 'bi-trophy', '#f59e0b')}
                    </div>
                    <div class="tf-card">
                        <div class="d-flex justify-content-between align-items-center mb-3">
                            <h6 class="fw-bold mb-0">Saved Stopwatch Sessions</h6>
                            ${summary.recentSessions.length ? `<button class="btn btn-sm btn-outline-danger" id="swClearHistoryBtn"><i class="bi bi-arrow-counterclockwise me-1"></i>Reset History</button>` : ''}
                        </div>
                        ${summary.recentSessions.length ? `
                        <div class="table-responsive">
                            <table class="table table-sm align-middle mb-0">
                                <thead><tr><th>Task</th><th>Elapsed</th><th>Recorded</th><th class="text-end">Action</th></tr></thead>
                                <tbody>
                                    ${summary.recentSessions.map(s => `
                                        <tr>
                                            <td>${s.taskTitle ? TF.esc(s.taskTitle) : '<span class="text-secondary">General</span>'}</td>
                                            <td><span class="badge text-bg-primary">${formatDurationHuman(s.elapsedSeconds || (s.durationMinutes * 60))}</span></td>
                                            <td class="small text-secondary">${TF.formatDateTime(s.endedAt || s.startedAt)}</td>
                                            <td class="text-end"><button class="btn btn-sm btn-link text-danger p-0 js-del-sw" data-id="${s.id}" title="Delete session"><i class="bi bi-trash"></i></button></td>
                                        </tr>
                                    `).join('')}
                                </tbody>
                            </table>
                        </div>` : '<div class="tf-empty py-4"><i class="bi bi-alarm"></i><div class="small">Start the stopwatch and click Save to log your session.</div></div>'}
                    </div>
                </div>
            </div>
        `;

        function renderLapsHtml() {
            if (!swState.laps.length) {
                return '<div class="small text-secondary">Click Lap while running to record split times.</div>';
            }
            return `
                <div class="table-responsive" style="max-height:220px;overflow-y:auto;">
                    <table class="table table-sm align-middle mb-0">
                        <thead><tr><th>Lap</th><th>Split</th><th>Total</th></tr></thead>
                        <tbody>
                            ${swState.laps.slice().reverse().map(l => `
                                <tr>
                                    <td class="fw-semibold">#${l.index}</td>
                                    <td class="tf-kpi-num">${l.split}</td>
                                    <td class="tf-kpi-num text-secondary">${l.total}</td>
                                </tr>
                            `).join('')}
                        </tbody>
                    </table>
                </div>
            `;
        }

        const updateSwDisplay = () => {
            const mainEl = document.getElementById('swClockMain');
            const csEl = document.getElementById('swClockCs');
            if (!mainEl || !csEl) return;
            const formatted = formatStopwatchMs(currentStopwatchMs());
            mainEl.textContent = formatted.main;
            csEl.textContent = formatted.cs;
        };

        if (swState.running && !swState.intervalId) {
            swState.intervalId = setInterval(() => {
                if (TF.getCurrentView() === 'stopwatch') updateSwDisplay();
            }, 50);
        } else if (swState.running) {
            clearInterval(swState.intervalId);
            swState.intervalId = setInterval(() => {
                if (TF.getCurrentView() === 'stopwatch') updateSwDisplay();
            }, 50);
        }

        document.getElementById('swTaskSelect').addEventListener('change', (e) => {
            swState.taskId = e.target.value;
        });

        document.getElementById('swStartPauseBtn').addEventListener('click', () => {
            if (swState.running) {
                swState.accumulatedMs = currentStopwatchMs();
                swState.running = false;
                clearInterval(swState.intervalId);
                swState.intervalId = null;
            } else {
                swState.startedAtMs = Date.now();
                swState.running = true;
                swState.intervalId = setInterval(() => {
                    if (TF.getCurrentView() === 'stopwatch') updateSwDisplay();
                }, 50);
            }
            renderStopwatch();
        });

        document.getElementById('swLapBtn').addEventListener('click', () => {
            if (!swState.running) return;
            const totalMs = currentStopwatchMs();
            const prevTotal = swState.laps.length ? swState.laps[swState.laps.length - 1].totalMs : 0;
            const splitFmt = formatStopwatchMs(totalMs - prevTotal);
            const totalFmt = formatStopwatchMs(totalMs);
            swState.laps.push({
                index: swState.laps.length + 1,
                totalMs,
                split: `${splitFmt.main}${splitFmt.cs}`,
                total: `${totalFmt.main}${totalFmt.cs}`
            });
            document.getElementById('swLapsContainer').innerHTML = renderLapsHtml();
        });

        document.getElementById('swResetBtn').addEventListener('click', () => {
            clearInterval(swState.intervalId);
            swState.intervalId = null;
            swState.running = false;
            swState.accumulatedMs = 0;
            swState.laps = [];
            renderStopwatch();
        });

        document.getElementById('swSaveBtn').addEventListener('click', async () => {
            const elapsedSec = Math.floor(currentStopwatchMs() / 1000);
            if (elapsedSec < 1) {
                TF.toast('Run the stopwatch for at least 1 second before saving.', 'warning');
                return;
            }
            clearInterval(swState.intervalId);
            swState.intervalId = null;
            swState.running = false;
            try {
                await TF.api.post('/api/stopwatch/sessions', {
                    taskId: swState.taskId ? Number(swState.taskId) : null,
                    sessionType: 'STOPWATCH',
                    durationMinutes: Math.max(1, Math.round(elapsedSec / 60)),
                    elapsedSeconds: elapsedSec,
                    completed: true
                });
                swState.accumulatedMs = 0;
                swState.laps = [];
                TF.toast(`Saved ${formatDurationHuman(elapsedSec)} stopwatch session!`);
                renderStopwatch();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        const clearSwBtn = document.getElementById('swClearHistoryBtn');
        if (clearSwBtn) {
            clearSwBtn.addEventListener('click', async () => {
                if (await TF.confirm('Reset Stopwatch History', 'Delete all saved stopwatch sessions?', 'Reset', 'btn-danger')) {
                    try {
                        const res = await TF.api.del('/api/stopwatch/sessions');
                        TF.toast(res.message, 'info');
                        renderStopwatch();
                    } catch (err) {
                        TF.toast(err.message, 'danger');
                    }
                }
            });
        }

        container.querySelectorAll('.js-del-sw').forEach(btn => {
            btn.addEventListener('click', async () => {
                try {
                    await TF.api.del(`/api/stopwatch/sessions/${btn.dataset.id}`);
                    TF.toast('Stopwatch session deleted.', 'info');
                    renderStopwatch();
                } catch (err) {
                    TF.toast(err.message, 'danger');
                }
            });
        });
    }

    TF.views = {
        renderDashboard,
        renderCategories,
        renderCalendar,
        renderNotes,
        renderAnalytics,
        renderDailyGoals,
        renderPomodoro,
        renderStopwatch,
        renderNotifications,
        renderProfile,
        renderSettings,
        initSharedModals
    };
})(window.TaskFlow);
