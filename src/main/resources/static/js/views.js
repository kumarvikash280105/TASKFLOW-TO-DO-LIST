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
        const [summary, analytics, recs, todayTasks, upcomingTasks, activities, scoreData] = await Promise.all([
            TF.api.get('/api/dashboard/summary'),
            TF.api.get('/api/analytics/overview'),
            TF.api.get('/api/recommendations'),
            TF.api.get('/api/dashboard/today'),
            TF.api.get('/api/dashboard/upcoming'),
            TF.api.get('/api/dashboard/activities'),
            TF.api.get('/api/productivity/score').catch(() => ({
                score: 0, grade: 'D (Starter)', totalFocusHoursAllTime: 0, weeklyFocusHours: 0,
                todayFocusHours: 0, pomodoroFocusMinutes: 0, stopwatchFocusMinutes: 0, habitStreakDays: 0, advice: ''
            }))
        ]);

        const user = TF.getCurrentUser ? TF.getCurrentUser() : null;
        const displayName = user && user.fullName ? user.fullName : (user && user.username ? user.username : 'there');
        const firstName = displayName.split(' ')[0];
        const todayLabel = new Date().toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric', year: 'numeric' });
        const pomoTotalHours = (Math.round(((scoreData.pomodoroFocusMinutes || 0) / 60) * 10) / 10).toFixed(1);
        const container = document.getElementById('viewContainer');

        container.innerHTML = `
            <!-- 1. Welcome Section -->
            <div class="tf-hero-card mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                    <div>
                        <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
                            <span class="tf-hero-pill tf-pill-date"><i class="bi bi-calendar3"></i>${TF.esc(todayLabel)}</span>
                            <span class="tf-hero-pill tf-pill-streak"><i class="bi bi-fire"></i>${summary.productivityStreakDays} day streak</span>
                            <span class="tf-hero-pill tf-pill-rate"><i class="bi bi-speedometer2"></i>Score: ${scoreData.score}/100</span>
                        </div>
                        <h2 class="h4 fw-bold mb-1">${getGreeting()}, ${TF.esc(firstName)}</h2>
                        ${summary.motivationalQuote
                            ? `<div class="tf-hero-quote"><i class="bi bi-stars text-primary"></i><span>"${TF.esc(summary.motivationalQuote)}"</span></div>`
                            : `<p class="text-secondary small mb-0">Welcome back, ${TF.esc(displayName)} — here is your workspace command center for today.</p>`}
                    </div>
                    <div class="d-flex flex-wrap gap-2">
                        <button class="btn btn-outline-primary btn-sm fw-medium px-3 py-2" id="heroKanbanBtn"><i class="bi bi-kanban me-1"></i>Kanban</button>
                        <button class="btn btn-outline-secondary btn-sm fw-medium px-3 py-2" id="heroAnalyticsBtn"><i class="bi bi-bar-chart-line me-1"></i>Analytics</button>
                    </div>
                </div>
            </div>

            <!-- 2. Quick Actions -->
            <div class="row g-2 mb-3">
                <div class="col-12 col-sm-4">
                    <button type="button" class="tf-qa-btn w-100" id="qaCreateTaskBtn">
                        <span class="tf-stat-icon" style="background:rgba(79,70,229,0.14);color:#4f46e5;"><i class="bi bi-plus-square-fill"></i></span>
                        <div>
                            <div class="fw-bold small">Create Task</div>
                            <div class="tf-xs text-secondary">Add deadline or priority (N)</div>
                        </div>
                    </button>
                </div>
                <div class="col-12 col-sm-4">
                    <button type="button" class="tf-qa-btn w-100" id="qaAddNoteBtn">
                        <span class="tf-stat-icon" style="background:rgba(245,158,11,0.14);color:#f59e0b;"><i class="bi bi-journal-plus"></i></span>
                        <div>
                            <div class="fw-bold small">Add Note</div>
                            <div class="tf-xs text-secondary">Capture quick idea (Shift+N)</div>
                        </div>
                    </button>
                </div>
                <div class="col-12 col-sm-4">
                    <button type="button" class="tf-qa-btn w-100" id="qaStartTimerBtn">
                        <span class="tf-stat-icon" style="background:rgba(16,185,129,0.14);color:#10b981;"><i class="bi bi-play-circle-fill"></i></span>
                        <div>
                            <div class="fw-bold small">Start Timer</div>
                            <div class="tf-xs text-secondary">Open Pomodoro / Stopwatch</div>
                        </div>
                    </button>
                </div>
            </div>

            <!-- 3. Statistics Cards: Total, Pending, Completed, Overdue -->
            <div class="row g-3 mb-3">
                ${kpiCard('Total', summary.totalTasks, `${summary.inProgressTasks} currently in progress`, 'bi-collection', '#4f46e5', 'all')}
                ${kpiCard('Pending', summary.pendingTasks, 'Waiting to be started', 'bi-hourglass-split', '#f59e0b', 'pending')}
                ${kpiCard('Completed', summary.completedTasks, `${summary.completionPercentage}% completion rate`, 'bi-check2-circle', '#10b981', 'completed')}
                ${kpiCard('Overdue', summary.overdueTasks, summary.overdueTasks > 0 ? 'Needs immediate attention' : 'All tasks on track', 'bi-exclamation-triangle', '#ef4444', 'overdue')}
            </div>

            <!-- Smart Assistant Strip -->
            <div class="tf-card mb-3" style="border-left: 4px solid var(--tf-primary);">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                    <div class="d-flex align-items-start gap-3 min-w-0">
                        <span class="tf-stat-icon" style="background:rgba(79,70,229,0.14);color:#4f46e5;">
                            <i class="bi bi-cpu"></i>
                        </span>
                        <div class="min-w-0">
                            <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
                                <span class="fw-bold small text-uppercase text-primary">Your Smart Assistant</span>
                                ${recs.overloadedDays.length ? `<span class="badge text-bg-warning text-dark tf-xs"><i class="bi bi-calendar-exclamation me-1"></i>Busy day: ${TF.formatDate(recs.overloadedDays[0].date)} (${recs.overloadedDays[0].taskCount} tasks)</span>` : ''}
                            </div>
                            <div class="small fw-medium">${TF.esc(recs.summaryMessage)}</div>
                        </div>
                    </div>
                    <div class="d-flex flex-wrap gap-2 flex-shrink-0">
                        ${recs.topRecommendation ? `<button class="btn btn-sm btn-outline-primary fw-medium" id="dashTopRecBtn" data-task-id="${recs.topRecommendation.taskId}"><i class="bi bi-lightning-charge me-1"></i>Open Top Task</button>` : ''}
                        <button class="btn btn-sm btn-primary fw-semibold" data-jump="habits"><i class="bi bi-grid-3x3-gap me-1"></i>Habits (${scoreData.habitStreakDays}d)</button>
                    </div>
                </div>
            </div>

            <!-- 4. Weekly Activity Chart + 5. Daily Goals & 6. Focus Time -->
            <div class="row g-3 mb-3">
                <div class="col-lg-8">
                    <div class="tf-card h-100 d-flex flex-column">
                        <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                            <div>
                                <h6 class="fw-bold mb-0">Weekly Activity</h6>
                                <div class="tf-xs text-secondary">Tasks created vs. completed across the past 7 days</div>
                            </div>
                            <button class="btn btn-sm btn-outline-primary" data-jump="analytics">Full Analytics</button>
                        </div>
                        <div class="flex-grow-1 position-relative mb-3" style="min-height:220px;">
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
                                    <div class="tf-xs text-secondary">Productivity Score</div>
                                    <div class="h5 fw-bold tf-kpi-num mb-0">${scoreData.score}/100</div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>

                <div class="col-lg-4 d-flex flex-column gap-3">
                    <!-- Daily Goals Card -->
                    <div class="tf-card">
                        <div class="d-flex justify-content-between align-items-center mb-2">
                            <h6 class="fw-bold mb-0"><i class="bi bi-bullseye text-primary me-2"></i>Daily Goals</h6>
                            <button class="btn btn-sm btn-link p-0 text-decoration-none" id="dashManageGoalBtn">Adjust</button>
                        </div>
                        <div class="d-flex justify-content-between small mb-1">
                            <span class="text-secondary">${summary.dailyGoalCompleted} of ${summary.dailyGoalTarget} tasks done</span>
                            <span class="fw-bold ${summary.dailyGoalAchieved ? 'text-success' : 'text-primary'}">${summary.dailyGoalProgressPercent}%</span>
                        </div>
                        <div class="progress mb-2" style="height:10px;border-radius:999px;">
                            <div class="progress-bar ${summary.dailyGoalAchieved ? 'bg-success' : ''}" style="width:${summary.dailyGoalProgressPercent}%;border-radius:999px;"></div>
                        </div>
                        <div class="tf-xs text-secondary">
                            ${summary.dailyGoalAchieved ? '<i class="bi bi-check-circle-fill text-success me-1"></i>Daily target achieved!' : 'Complete today\'s goal to build your streak.'}
                        </div>
                    </div>

                    <!-- Focus Time Card (Total Pomodoro Hours) -->
                    <div class="tf-card flex-grow-1 d-flex flex-column justify-content-between">
                        <div>
                            <div class="d-flex justify-content-between align-items-center mb-2">
                                <h6 class="fw-bold mb-0"><i class="bi bi-stopwatch text-success me-2"></i>Focus Time</h6>
                                <button class="btn btn-sm btn-link p-0 text-decoration-none" data-jump="pomodoro">Open Timer</button>
                            </div>
                            <div class="d-flex align-items-baseline gap-2 mb-1">
                                <span class="h2 fw-bold tf-kpi-num mb-0 text-primary">${pomoTotalHours}h</span>
                                <span class="small text-secondary">Total Pomodoro Hours (${scoreData.pomodoroFocusMinutes} min)</span>
                            </div>
                            <div class="row g-2 mt-2">
                                <div class="col-6">
                                    <div class="tf-metric-tile py-2">
                                        <div class="tf-xs text-secondary">Today Focus</div>
                                        <div class="fw-bold small">${scoreData.todayFocusHours}h</div>
                                    </div>
                                </div>
                                <div class="col-6">
                                    <div class="tf-metric-tile py-2">
                                        <div class="tf-xs text-secondary">All Focus + Sw</div>
                                        <div class="fw-bold small">${scoreData.totalFocusHoursAllTime}h</div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- 7. Today's Tasks + 8. Upcoming Deadlines + Recent Activities & Workload -->
            <div class="row g-3">
                <div class="col-lg-4">
                    <div class="tf-card h-100">
                        <div class="d-flex justify-content-between align-items-center mb-3">
                            <div>
                                <h6 class="fw-bold mb-0">Today's Tasks</h6>
                                <div class="tf-xs text-secondary">${todayTasks.length} needing attention today</div>
                            </div>
                            <button class="btn btn-sm btn-link p-0 text-decoration-none" data-jump="today">View all</button>
                        </div>
                        ${todayTasks.length ? todayTasks.slice(0, 6).map(t => miniTaskRow(t, false)).join('') : TF.emptyState({
                            title: 'Clear schedule for today',
                            subtitle: 'No urgent tasks scheduled yet.',
                            illustration: 'tasks',
                            actionText: 'Schedule Task',
                            actionId: 'dashAddTodayBtn'
                        })}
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
                        ${upcomingTasks.length ? upcomingTasks.slice(0, 6).map(t => miniTaskRow(t, true)).join('') : TF.emptyState({
                            title: 'No upcoming deadlines',
                            subtitle: 'You have no approaching due dates in the next 14 days.',
                            illustration: 'calendar'
                        })}
                    </div>
                </div>

                <div class="col-lg-4">
                    <div class="tf-card h-100">
                        <div class="d-flex justify-content-between align-items-center mb-2">
                            <div>
                                <h6 class="fw-bold mb-0">Recent Activities</h6>
                                <div class="tf-xs text-secondary">Workspace status mix &amp; activity</div>
                            </div>
                            ${activities.length ? `<button class="btn btn-sm btn-outline-danger py-0 px-2 tf-xs" id="clearActivitiesBtn"><i class="bi bi-trash me-1"></i>Clear</button>` : ''}
                        </div>
                        <div class="position-relative mb-2" style="height:125px;">
                            <canvas id="dashOverviewChart"></canvas>
                        </div>
                        ${activities.length ? activities.slice(0, 4).map(a => {
                            const meta = activityMeta(a.action);
                            return `
                            <div class="tf-feed-item d-flex align-items-start justify-content-between gap-2 border-bottom">
                                <div class="d-flex align-items-start gap-2 min-w-0">
                                    <span class="tf-activity-dot mt-1" style="background:${meta.color}18;color:${meta.color};">
                                        <i class="bi ${meta.icon}"></i>
                                    </span>
                                    <div class="min-w-0">
                                        <div class="small text-truncate">${TF.esc(a.description)}</div>
                                        <div class="tf-xs text-secondary">${TF.formatDateTime(a.createdAt)}</div>
                                    </div>
                                </div>
                                <button class="btn btn-sm btn-link text-danger p-0 flex-shrink-0 js-del-activity" data-id="${a.id}" title="Delete activity">
                                    <i class="bi bi-x-lg"></i>
                                </button>
                            </div>`;
                        }).join('') : TF.emptyState({ title: 'No recent activity', subtitle: 'Your updates will appear here.', illustration: 'bell' })}
                    </div>
                </div>
            </div>
        `;

        document.getElementById('heroKanbanBtn').addEventListener('click', () => TF.navigateTo('kanban'));
        document.getElementById('heroAnalyticsBtn').addEventListener('click', () => TF.navigateTo('analytics'));
        document.getElementById('qaCreateTaskBtn').addEventListener('click', () => TF.tasks.openTaskModal());
        document.getElementById('qaAddNoteBtn').addEventListener('click', () => openNoteModal(null));
        document.getElementById('qaStartTimerBtn').addEventListener('click', () => TF.navigateTo('pomodoro'));
        document.getElementById('dashManageGoalBtn').addEventListener('click', () => TF.navigateTo('goals'));
        const topRecBtn = document.getElementById('dashTopRecBtn');
        if (topRecBtn) {
            topRecBtn.addEventListener('click', () => TF.tasks.openTaskDetail(Number(topRecBtn.dataset.taskId)));
        }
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
                <div class="d-flex flex-wrap align-items-center gap-2">
                    <button class="btn btn-outline-primary btn-sm" id="calWeeklyBtn"><i class="bi bi-calendar-week me-1"></i>Weekly Planner</button>
                    <button class="btn btn-outline-primary btn-sm" id="openCalSyncBtn"><i class="bi bi-google me-1"></i>Google Calendar Sync</button>
                    <button class="btn btn-outline-secondary btn-sm" id="exportAllIcsBtn"><i class="bi bi-download me-1"></i>Export .ics</button>
                    <div class="btn-group btn-group-sm">
                        <button class="btn ${calState.mode === 'month' ? 'btn-primary' : 'btn-outline-primary'}" data-cal-mode="month">Month</button>
                        <button class="btn ${calState.mode === 'week' ? 'btn-primary' : 'btn-outline-primary'}" data-cal-mode="week">Week</button>
                        <button class="btn ${calState.mode === 'day' ? 'btn-primary' : 'btn-outline-primary'}" data-cal-mode="day">Day</button>
                    </div>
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
        document.getElementById('exportAllIcsBtn').addEventListener('click', downloadAllCalendarIcs);
        document.getElementById('openCalSyncBtn').addEventListener('click', openGoogleCalendarSyncModal);
        document.getElementById('calWeeklyBtn').addEventListener('click', () => TF.navigateTo('weekly'));
    }

    async function downloadAllCalendarIcs() {
        try {
            const res = await TF.api.raw('/api/calendar/export.ics');
            const blob = await res.blob();
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = 'taskflow-tasks.ics';
            document.body.appendChild(a);
            a.click();
            a.remove();
            URL.revokeObjectURL(url);
            TF.toast('Workspace calendar (.ics) downloaded.');
        } catch (err) {
            TF.toast(err.message, 'danger');
        }
    }

    async function openGoogleCalendarSyncModal() {
        const body = document.getElementById('calendarSyncBody');
        body.innerHTML = '<div class="text-center py-3"><div class="spinner-border spinner-border-sm text-primary"></div></div>';
        bootstrap.Modal.getOrCreateInstance(document.getElementById('calendarSyncModal')).show();

        const renderSyncInfo = (info) => {
            body.innerHTML = `
                <p class="small text-secondary mb-3">
                    Synchronize your TaskFlow deadlines with <strong>Google Calendar</strong> using your private live <code>.ics</code> feed, or download an instant snapshot file.
                </p>
                <div class="d-grid gap-2 mb-3">
                    <a href="${TF.esc(info.googleSubscribeUrl)}" target="_blank" rel="noopener" class="btn btn-primary fw-semibold">
                        <i class="bi bi-calendar-plus me-1"></i>Subscribe in Google Calendar
                    </a>
                    <button class="btn btn-outline-secondary" id="syncDownloadIcsBtn">
                        <i class="bi bi-download me-1"></i>Download Workspace .ics Snapshot
                    </button>
                </div>
                <label class="form-label tf-xs fw-semibold text-secondary mb-1">Private Calendar Subscription URL (Add by URL in Google Calendar)</label>
                <div class="input-group input-group-sm mb-2">
                    <input type="text" class="form-control" id="calFeedUrlInput" value="${TF.esc(info.feedUrl)}" readonly>
                    <button class="btn btn-outline-primary" id="copyCalFeedBtn" type="button">Copy</button>
                </div>
                <div class="d-flex justify-content-between align-items-center mt-3">
                    <span class="tf-xs text-secondary">Regenerating invalidates old feed URLs.</span>
                    <button class="btn btn-sm btn-outline-warning" id="regenCalFeedBtn"><i class="bi bi-arrow-clockwise me-1"></i>Regenerate Link</button>
                </div>
            `;
            document.getElementById('syncDownloadIcsBtn').addEventListener('click', downloadAllCalendarIcs);
            document.getElementById('copyCalFeedBtn').addEventListener('click', async () => {
                try {
                    await navigator.clipboard.writeText(info.feedUrl);
                    TF.toast('Subscription URL copied!');
                } catch {
                    document.getElementById('calFeedUrlInput').select();
                    document.execCommand('copy');
                    TF.toast('Subscription URL copied!');
                }
            });
            document.getElementById('regenCalFeedBtn').addEventListener('click', async () => {
                const updated = await TF.api.post('/api/calendar/feed-info/regenerate');
                TF.toast('Private feed link regenerated.', 'info');
                renderSyncInfo(updated);
            });
        };

        try {
            const info = await TF.api.get('/api/calendar/feed-info');
            renderSyncInfo(info);
        } catch (err) {
            body.innerHTML = `<div class="alert alert-danger small">${TF.esc(err.message)}</div>`;
        }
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
                }).join('') : `<div class="col-12"><div class="tf-card">${TF.emptyState({
                    title: 'No notes yet',
                    subtitle: 'Capture ideas, meeting notes, or study checklists.',
                    illustration: 'notes',
                    actionText: 'Create Note',
                    actionId: 'emptyAddNoteBtn'
                })}</div></div>`}
            </div>
        `;

        const emptyAddNoteBtn = document.getElementById('emptyAddNoteBtn');
        if (emptyAddNoteBtn) emptyAddNoteBtn.addEventListener('click', () => openNoteModal(null));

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
        const [data, scoreData] = await Promise.all([
            TF.api.get('/api/analytics/overview'),
            TF.api.get('/api/productivity/score')
        ]);
        const colors = chartColors();
        const container = document.getElementById('viewContainer');

        container.innerHTML = `
            <div class="mb-3">
                <h2 class="h5 fw-bold mb-0">Productivity Analytics &amp; Focus Statistics</h2>
                <p class="text-secondary small mb-0">Real-time productivity score, focus hours, and completion trends computed from your database.</p>
            </div>

            <div class="tf-card mb-3">
                <div class="row g-3 align-items-center">
                    <div class="col-lg-5 d-flex align-items-center gap-3">
                        <div class="tf-score-circle">
                            <div class="h3 fw-bold mb-0">${scoreData.score}</div>
                            <div class="tf-xs text-secondary">/ 100 pts</div>
                        </div>
                        <div>
                            <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
                                <span class="h6 fw-bold mb-0">Productivity Score</span>
                                <span class="badge text-bg-primary">${TF.esc(scoreData.grade)}</span>
                            </div>
                            <p class="small text-secondary mb-2">${TF.esc(scoreData.advice)}</p>
                            <div class="d-flex flex-wrap gap-2 tf-xs">
                                <span class="badge text-bg-light text-dark border">Total Focus: <strong>${scoreData.totalFocusHoursAllTime}h</strong></span>
                                <span class="badge text-bg-light text-dark border">This Week: <strong>${scoreData.weeklyFocusHours}h</strong></span>
                                <span class="badge text-bg-light text-dark border">Today: <strong>${scoreData.todayFocusHours}h</strong></span>
                            </div>
                        </div>
                    </div>
                    <div class="col-lg-7">
                        <div class="row g-2">
                            ${scorePillarBar('Task Completion', scoreData.taskCompletionPoints, 40, '#4f46e5')}
                            ${scorePillarBar('Focus Time', scoreData.focusTimePoints, 25, '#0ea5e9')}
                            ${scorePillarBar('Streak &amp; Goals', scoreData.streakGoalPoints, 20, '#f59e0b')}
                            ${scorePillarBar('Habit Consistency', scoreData.habitPoints, 15, '#10b981')}
                        </div>
                        <div class="tf-xs text-secondary mt-2">
                            Focus breakdown (all-time): <strong>${scoreData.pomodoroFocusMinutes}m</strong> Pomodoro + <strong>${scoreData.stopwatchFocusMinutes}m</strong> Stopwatch
                        </div>
                    </div>
                </div>
            </div>

            <div class="row g-3 mb-3">
                ${statCard('Productivity Rate', data.productivityPercentage + '%', 'bi-graph-up-arrow', '#4f46e5')}
                ${statCard('Total Focused Hours', scoreData.totalFocusHoursAllTime + 'h', 'bi-hourglass-split', '#0ea5e9')}
                ${statCard('Current Streak', data.currentStreakDays + ' days', 'bi-fire', '#f59e0b')}
                ${statCard('Most Productive Day', data.mostProductiveDay, 'bi-award', '#10b981')}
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

    // ==================== 6. DAILY GOALS & SMART ASSISTANT ====================
    let recTab = 'recommended';

    async function renderDailyGoals() {
        const todayGoal = await TF.api.get('/api/goals/today');
        const [history, summary, recs] = await Promise.all([
            TF.api.get('/api/goals/history'),
            TF.api.get('/api/dashboard/summary'),
            TF.api.get('/api/recommendations')
        ]);

        const achievedDays = history.filter(g => g.achieved).length;
        const achievementRate = history.length ? Math.round((achievedDays * 100) / history.length) : 0;

        const renderRecList = (items, emptyMsg) => {
            if (!items || !items.length) {
                return `<div class="tf-empty py-3"><i class="bi bi-check2-circle"></i><div class="small">${TF.esc(emptyMsg)}</div></div>`;
            }
            return items.map((item, idx) => `
                <div class="tf-feed-item d-flex flex-wrap align-items-center justify-content-between gap-2 border-bottom">
                    <div class="d-flex align-items-start gap-2 min-w-0">
                        <span class="badge rounded-pill ${idx === 0 && recTab === 'recommended' ? 'text-bg-primary' : 'text-bg-secondary'} mt-1">#${idx + 1}</span>
                        <div class="min-w-0">
                            <div class="d-flex flex-wrap align-items-center gap-2">
                                <span class="fw-semibold small js-rec-open" data-id="${item.taskId}" style="cursor:pointer;">${TF.esc(item.title)}</span>
                                <span class="badge tf-prio-${item.priority}">${item.priority}</span>
                                ${item.overdue ? '<span class="badge text-bg-danger">OVERDUE</span>' : ''}
                                ${item.categoryName ? `<span class="tf-xs fw-medium" style="color:${TF.esc(item.categoryColor || '#6366f1')}">● ${TF.esc(item.categoryName)}</span>` : ''}
                            </div>
                            <div class="tf-xs text-secondary mt-1">
                                <i class="bi bi-lightbulb text-warning me-1"></i>${TF.esc(item.reason)}
                                ${item.dueDate ? ` · Due ${TF.formatDate(item.dueDate)}` : ''}
                            </div>
                        </div>
                    </div>
                    <div class="d-flex gap-1 flex-shrink-0">
                        <button class="btn btn-sm btn-outline-success js-rec-complete" data-id="${item.taskId}" title="Mark as completed"><i class="bi bi-check2"></i> Done</button>
                        <button class="btn btn-sm btn-outline-secondary js-rec-open" data-id="${item.taskId}" title="View details"><i class="bi bi-eye"></i></button>
                    </div>
                </div>
            `).join('');
        };

        const renderBusyDays = (days) => {
            if (!days || !days.length) {
                return '<div class="tf-empty py-3"><i class="bi bi-calendar-check"></i><div class="small">No overloaded days detected in the next 14 days.</div></div>';
            }
            return days.map(d => `
                <div class="tf-feed-item d-flex align-items-center justify-content-between gap-2 border-bottom">
                    <div>
                        <div class="fw-semibold small text-warning-emphasis"><i class="bi bi-exclamation-triangle-fill text-warning me-1"></i>${TF.formatDate(d.date)} · ${d.taskCount} tasks scheduled</div>
                        <div class="tf-xs text-secondary">${TF.esc(d.message)}</div>
                    </div>
                    <button class="btn btn-sm btn-outline-primary flex-shrink-0 js-jump-cal" data-date="${d.date}">Inspect</button>
                </div>
            `).join('');
        };

        const activeTabHtml = () => {
            if (recTab === 'overdue') return renderRecList(recs.overdueTasks, 'No overdue tasks! Great job staying on top of deadlines.');
            if (recTab === 'high') return renderRecList(recs.highPriorityTasks, 'No active high-priority tasks right now.');
            if (recTab === 'approaching') return renderRecList(recs.approachingDeadlineTasks, 'No deadlines in the next 3 days.');
            if (recTab === 'busy') return renderBusyDays(recs.overloadedDays);
            return renderRecList(recs.recommendedTasks, 'All caught up! Add a new task to receive recommendations.');
        };

        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Daily Goals &amp; Smart Assistant</h2>
                    <p class="text-secondary small mb-0">Set daily completion targets, monitor streaks, and get rule-based task recommendations.</p>
                </div>
                <button class="btn btn-primary btn-sm fw-semibold" id="goalsNewTaskBtn"><i class="bi bi-plus-lg me-1"></i>New Task</button>
            </div>

            <!-- Goal Summary KPIs -->
            <div class="row g-3 mb-3">
                ${statCard("Today's Progress", `${todayGoal.completedCount} / ${todayGoal.targetCount}`, 'bi-bullseye', '#4f46e5')}
                ${statCard('Current Streak', `${summary.productivityStreakDays} days`, 'bi-fire', '#f59e0b')}
                ${statCard('Goals Achieved', `${achievedDays} / ${history.length}`, 'bi-trophy', '#10b981')}
                ${statCard('Consistency Rate', `${achievementRate}%`, 'bi-graph-up-arrow', '#0ea5e9')}
            </div>

            <!-- Your Smart Assistant -->
            <div class="tf-card mb-3" style="border-left: 4px solid var(--tf-primary);">
                <div class="d-flex flex-wrap justify-content-between align-items-start gap-3 mb-3">
                    <div>
                        <div class="d-flex align-items-center gap-2 mb-1">
                            <span class="tf-hero-pill tf-pill-date"><i class="bi bi-cpu"></i>Your Smart Assistant</span>
                            <span class="tf-xs text-secondary">Rule-based priority &amp; deadline advisor</span>
                        </div>
                        <p class="fw-medium mb-0 mt-2">"${TF.esc(recs.summaryMessage)}"</p>
                    </div>
                    ${recs.topRecommendation ? `
                    <div class="p-2 rounded border bg-body-tertiary d-flex align-items-center gap-3 flex-shrink-0">
                        <div>
                            <div class="tf-xs text-secondary fw-semibold text-uppercase">Start Next</div>
                            <div class="small fw-bold">${TF.esc(recs.topRecommendation.title)}</div>
                            <div class="tf-xs text-primary">${TF.esc(recs.topRecommendation.reason)}</div>
                        </div>
                        <button class="btn btn-sm btn-success fw-semibold js-rec-complete" data-id="${recs.topRecommendation.taskId}">
                            <i class="bi bi-check2-circle me-1"></i>Complete
                        </button>
                    </div>` : ''}
                </div>

                <!-- Smart Insights Strip -->
                <div class="row g-2 mb-3">
                    ${recs.insights.map(ins => `
                        <div class="col-md-6 col-xl-3">
                            <div class="p-2 rounded border h-100 bg-body-tertiary">
                                <div class="d-flex align-items-center gap-2 mb-1">
                                    <span class="badge text-bg-${ins.severity}">${TF.esc(ins.title)}</span>
                                </div>
                                <div class="tf-xs text-secondary">${TF.esc(ins.message)}</div>
                            </div>
                        </div>
                    `).join('')}
                </div>

                <!-- Recommendation Category Tabs -->
                <div class="d-flex flex-wrap gap-1 mb-2">
                    <button class="btn btn-sm ${recTab === 'recommended' ? 'btn-primary' : 'btn-outline-secondary'} js-rec-tab" data-tab="recommended">Recommended Order (${recs.recommendedTasks.length})</button>
                    <button class="btn btn-sm ${recTab === 'overdue' ? 'btn-danger' : 'btn-outline-danger'} js-rec-tab" data-tab="overdue">Overdue (${recs.overdueCount})</button>
                    <button class="btn btn-sm ${recTab === 'high' ? 'btn-primary' : 'btn-outline-secondary'} js-rec-tab" data-tab="high">High Priority (${recs.highPriorityCount})</button>
                    <button class="btn btn-sm ${recTab === 'approaching' ? 'btn-primary' : 'btn-outline-secondary'} js-rec-tab" data-tab="approaching">Deadlines Soon (${recs.approachingDeadlineTasks.length})</button>
                    <button class="btn btn-sm ${recTab === 'busy' ? 'btn-warning text-dark' : 'btn-outline-secondary'} js-rec-tab" data-tab="busy">Busy Days (${recs.overloadedDays.length})</button>
                </div>
                <div id="smartRecTabBody">${activeTabHtml()}</div>
            </div>

            <div class="row g-3">
                <div class="col-lg-5">
                    <div class="tf-card h-100">
                        <h6 class="fw-bold mb-3">Today's Target (${TF.formatDate(todayGoal.goalDate)})</h6>
                        <div class="alert ${todayGoal.achieved ? 'alert-success' : 'alert-primary'} py-2 small">
                            <i class="bi ${todayGoal.achieved ? 'bi-trophy-fill' : 'bi-bullseye'} me-1"></i>
                            ${TF.esc(todayGoal.statusMessage)}
                        </div>
                        <div class="d-flex justify-content-between small mb-1">
                            <span>Completed: <strong>${todayGoal.completedCount}</strong> / ${todayGoal.targetCount}</span>
                            <span class="fw-bold">${todayGoal.progressPercentage}%</span>
                        </div>
                        <div class="progress mb-3" style="height:12px;border-radius:999px;">
                            <div class="progress-bar ${todayGoal.achieved ? 'bg-success' : ''}" style="width:${todayGoal.progressPercentage}%;border-radius:999px;"></div>
                        </div>

                        <div class="mb-3">
                            <div class="tf-xs text-secondary fw-semibold mb-1">Quick Presets</div>
                            <div class="btn-group btn-group-sm w-100">
                                ${[3, 5, 8, 10].map(n => `
                                    <button type="button" class="btn ${todayGoal.targetCount === n ? 'btn-primary' : 'btn-outline-secondary'} js-goal-preset" data-target="${n}">${n} tasks</button>
                                `).join('')}
                            </div>
                        </div>

                        <form id="goalTargetForm" class="d-flex gap-2 align-items-end">
                            <div class="flex-grow-1">
                                <label class="form-label small fw-medium" for="goalTargetInput">Custom Daily Target</label>
                                <input type="number" class="form-control" id="goalTargetInput" min="1" max="100" value="${todayGoal.targetCount}" required>
                            </div>
                            <button type="submit" class="btn btn-primary fw-semibold">Update Target</button>
                        </form>
                    </div>
                </div>
                <div class="col-lg-7">
                    <div class="tf-card h-100">
                        <h6 class="fw-bold mb-3">Goal History (Last 30 Days)</h6>
                        <div class="table-responsive">
                            <table class="table table-sm align-middle mb-0">
                                <thead><tr><th>Date</th><th>Completed</th><th>Target</th><th style="min-width:120px;">Progress</th><th>Status</th></tr></thead>
                                <tbody>
                                    ${history.length ? history.map(g => `
                                        <tr>
                                            <td>${TF.formatDate(g.goalDate)}</td>
                                            <td>${g.completedCount}</td>
                                            <td>${g.targetCount}</td>
                                            <td>
                                                <div class="d-flex align-items-center gap-2">
                                                    <div class="progress flex-grow-1" style="height:6px;">
                                                        <div class="progress-bar ${g.achieved ? 'bg-success' : ''}" style="width:${g.progressPercentage}%"></div>
                                                    </div>
                                                    <span class="tf-xs">${g.progressPercentage}%</span>
                                                </div>
                                            </td>
                                            <td>${g.achieved ? '<span class="badge text-bg-success">Achieved</span>' : '<span class="badge text-bg-secondary">In Progress</span>'}</td>
                                        </tr>
                                    `).join('') : '<tr><td colspan="5" class="text-center text-secondary small py-3">No goal history yet.</td></tr>'}
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>
        `;

        document.getElementById('goalsNewTaskBtn').addEventListener('click', () => TF.tasks.openTaskModal());

        container.querySelectorAll('.js-rec-tab').forEach(btn => {
            btn.addEventListener('click', () => {
                recTab = btn.dataset.tab;
                renderDailyGoals();
            });
        });

        container.querySelectorAll('.js-rec-complete').forEach(btn => {
            btn.addEventListener('click', async () => {
                await TF.api.patch(`/api/tasks/${btn.dataset.id}/status`, { status: 'COMPLETED' });
                TF.toast('Recommended task completed!');
                TF.refreshBadgeCounts();
                renderDailyGoals();
            });
        });

        container.querySelectorAll('.js-rec-open').forEach(el => {
            el.addEventListener('click', () => TF.tasks.openTaskDetail(Number(el.dataset.id)));
        });

        container.querySelectorAll('.js-jump-cal').forEach(btn => {
            btn.addEventListener('click', () => {
                calState.anchor = new Date(btn.dataset.date + 'T00:00:00');
                calState.mode = 'day';
                TF.navigateTo('calendar');
            });
        });

        container.querySelectorAll('.js-goal-preset').forEach(btn => {
            btn.addEventListener('click', async () => {
                await TF.api.put('/api/goals/today', { targetCount: Number(btn.dataset.target) });
                TF.toast(`Daily target set to ${btn.dataset.target} tasks!`);
                renderDailyGoals();
            });
        });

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
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Pomodoro Focus Timer</h2>
                    <p class="text-secondary small mb-0">Stay focused in timed intervals and track completed focus sessions.</p>
                </div>
                <div class="btn-group btn-group-sm">
                    <button class="btn btn-primary" type="button"><i class="bi bi-stopwatch me-1"></i>Pomodoro</button>
                    <button class="btn btn-outline-primary" type="button" id="pomoTabStopwatchBtn"><i class="bi bi-alarm me-1"></i>Stopwatch</button>
                </div>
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

        document.getElementById('pomoTabStopwatchBtn').addEventListener('click', () => TF.navigateTo('stopwatch'));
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
                `).join('') : TF.emptyState({ title: 'No notifications to display', subtitle: 'You are all caught up on alerts and reminders.', illustration: 'bell' })}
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

        document.getElementById('habitForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('habitFormId').value;
            const payload = {
                name: document.getElementById('habitName').value.trim(),
                description: document.getElementById('habitDescription').value.trim() || null,
                frequency: document.getElementById('habitFrequency').value,
                targetPerWeek: Number(document.getElementById('habitTargetPerWeek').value || 7),
                color: document.getElementById('habitColor').value,
                icon: document.getElementById('habitIcon').value
            };
            try {
                if (id) await TF.api.put(`/api/habits/${id}`, payload);
                else await TF.api.post('/api/habits', payload);
                bootstrap.Modal.getInstance(document.getElementById('habitModal')).hide();
                TF.toast(id ? 'Habit updated!' : 'Habit created!');
                renderHabits();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('templateForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const id = document.getElementById('templateFormId').value;
            const catVal = document.getElementById('tplCategory').value;
            const payload = {
                name: document.getElementById('tplName').value.trim(),
                title: document.getElementById('tplTitle').value.trim(),
                description: document.getElementById('tplDescription').value.trim() || null,
                categoryId: catVal ? Number(catVal) : null,
                priority: document.getElementById('tplPriority').value,
                recurrenceType: document.getElementById('tplRecurrence').value,
                recurrenceInterval: Number(document.getElementById('tplInterval').value || 1),
                defaultSubtasks: document.getElementById('tplSubtasks').value.split(/\r?\n/).map(s => s.trim()).filter(Boolean)
            };
            try {
                if (id) await TF.api.put(`/api/templates/${id}`, payload);
                else await TF.api.post('/api/templates', payload);
                bootstrap.Modal.getInstance(document.getElementById('templateModal')).hide();
                TF.toast(id ? 'Template updated!' : 'Template created!');
                renderTemplates();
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
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Productivity Stopwatch</h2>
                    <p class="text-secondary small mb-0">Track exact open-ended work time, record laps, and save sessions to your log.</p>
                </div>
                <div class="btn-group btn-group-sm">
                    <button class="btn btn-outline-primary" type="button" id="swTabPomoBtn"><i class="bi bi-stopwatch me-1"></i>Pomodoro</button>
                    <button class="btn btn-primary" type="button"><i class="bi bi-alarm me-1"></i>Stopwatch</button>
                </div>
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

        document.getElementById('swTabPomoBtn').addEventListener('click', () => TF.navigateTo('pomodoro'));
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

    function scorePillarBar(label, pts, max, color) {
        const pct = max > 0 ? Math.min(100, Math.round((pts * 100) / max)) : 0;
        return `
            <div class="col-sm-6">
                <div class="d-flex justify-content-between tf-xs mb-1">
                    <span class="fw-medium">${label}</span>
                    <span class="fw-semibold">${pts} / ${max}</span>
                </div>
                <div class="progress" style="height:6px;">
                    <div class="progress-bar" style="width:${pct}%;background:${color};"></div>
                </div>
            </div>
        `;
    }

    // ==================== 11. WEEKLY PLANNER ====================
    function getMondayOfWeek(dateObj) {
        const d = new Date(dateObj);
        d.setHours(0, 0, 0, 0);
        const day = d.getDay();
        const diff = day === 0 ? -6 : 1 - day;
        d.setDate(d.getDate() + diff);
        return d;
    }

    let weekPlannerMonday = getMondayOfWeek(new Date());

    async function renderWeeklyPlanner() {
        const iso = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
        const monday = new Date(weekPlannerMonday);
        const sunday = new Date(monday);
        sunday.setDate(monday.getDate() + 6);

        const tasks = await TF.api.get(`/api/tasks/calendar?startDate=${iso(monday)}&endDate=${iso(sunday)}`);
        const byDate = {};
        const days = [];
        for (let i = 0; i < 7; i++) {
            const d = new Date(monday);
            d.setDate(monday.getDate() + i);
            const key = iso(d);
            days.push({
                iso: key,
                dayName: d.toLocaleDateString(undefined, { weekday: 'short' }),
                dateLabel: d.toLocaleDateString(undefined, { month: 'short', day: 'numeric' }),
                isToday: key === iso(new Date())
            });
            byDate[key] = [];
        }
        tasks.forEach(t => {
            if (t.dueDate && byDate[t.dueDate]) byDate[t.dueDate].push(t);
        });

        const totalWeek = tasks.length;
        const doneWeek = tasks.filter(t => t.status === 'COMPLETED').length;
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Weekly Planner</h2>
                    <p class="text-secondary small mb-0">
                        Plan Monday–Sunday at a glance (${days[0].dateLabel} – ${days[6].dateLabel}). Drag cards between days to reschedule.
                    </p>
                </div>
                <div class="d-flex flex-wrap align-items-center gap-2">
                    <button class="btn btn-outline-primary btn-sm" id="wkBackCalBtn"><i class="bi bi-calendar3 me-1"></i>Calendar View</button>
                    <span class="badge text-bg-light text-dark border">${doneWeek} / ${totalWeek} completed this week</span>
                    <div class="btn-group btn-group-sm">
                        <button class="btn btn-outline-secondary" id="wkPrevBtn"><i class="bi bi-chevron-left"></i></button>
                        <button class="btn btn-outline-secondary" id="wkThisBtn">This Week</button>
                        <button class="btn btn-outline-secondary" id="wkNextBtn"><i class="bi bi-chevron-right"></i></button>
                    </div>
                </div>
            </div>

            <div class="tf-week-board">
                ${days.map(day => {
                    const list = byDate[day.iso];
                    return `
                        <div class="tf-week-col ${day.isToday ? 'tf-week-col-today' : ''}" data-week-date="${day.iso}">
                            <div class="d-flex justify-content-between align-items-center mb-2 pb-2 border-bottom">
                                <div>
                                    <div class="fw-bold small ${day.isToday ? 'text-primary' : ''}">${day.dayName} ${day.isToday ? '· Today' : ''}</div>
                                    <div class="tf-xs text-secondary">${day.dateLabel}</div>
                                </div>
                                <button class="btn btn-sm btn-outline-primary py-0 px-2 js-wk-add" data-date="${day.iso}" title="Add task for ${day.dateLabel}">
                                    <i class="bi bi-plus"></i>
                                </button>
                            </div>
                            <div class="flex-grow-1 tf-week-list">
                                ${list.length ? list.map(t => `
                                    <div class="tf-week-task-card" draggable="true" data-task-id="${t.id}">
                                        <div class="d-flex align-items-start gap-2">
                                            <input class="form-check-input mt-1 js-wk-toggle" type="checkbox" data-id="${t.id}" ${t.status === 'COMPLETED' ? 'checked' : ''}>
                                            <div class="min-w-0 flex-grow-1 js-wk-open" data-id="${t.id}" style="cursor:pointer;">
                                                <div class="small fw-semibold ${t.status === 'COMPLETED' ? 'tf-task-title-done' : ''}">${TF.esc(t.title)}</div>
                                                <div class="d-flex flex-wrap align-items-center gap-1 mt-1">
                                                    <span class="badge tf-prio-${t.priority}" style="font-size:0.65rem;">${t.priority}</span>
                                                    ${t.categoryName ? `<span class="tf-xs" style="color:${TF.esc(t.categoryColor || '#6366f1')}">● ${TF.esc(t.categoryName)}</span>` : ''}
                                                    ${t.dueTime ? `<span class="tf-xs text-secondary">${t.dueTime.slice(0, 5)}</span>` : ''}
                                                </div>
                                            </div>
                                        </div>
                                    </div>
                                `).join('') : '<div class="tf-xs text-secondary text-center py-4 opacity-75">Drop tasks here</div>'}
                            </div>
                        </div>
                    `;
                }).join('')}
            </div>
        `;

        document.getElementById('wkBackCalBtn').addEventListener('click', () => TF.navigateTo('calendar'));
        document.getElementById('wkPrevBtn').addEventListener('click', () => {
            weekPlannerMonday.setDate(weekPlannerMonday.getDate() - 7);
            renderWeeklyPlanner();
        });
        document.getElementById('wkNextBtn').addEventListener('click', () => {
            weekPlannerMonday.setDate(weekPlannerMonday.getDate() + 7);
            renderWeeklyPlanner();
        });
        document.getElementById('wkThisBtn').addEventListener('click', () => {
            weekPlannerMonday = getMondayOfWeek(new Date());
            renderWeeklyPlanner();
        });

        container.querySelectorAll('.js-wk-add').forEach(btn => {
            btn.addEventListener('click', () => TF.tasks.openTaskModal(null, btn.dataset.date));
        });
        container.querySelectorAll('.js-wk-open').forEach(el => {
            el.addEventListener('click', () => TF.tasks.openTaskDetail(Number(el.dataset.id)));
        });
        container.querySelectorAll('.js-wk-toggle').forEach(cb => {
            cb.addEventListener('change', async () => {
                await TF.api.patch(`/api/tasks/${cb.dataset.id}/status`, { status: cb.checked ? 'COMPLETED' : 'PENDING' });
                TF.refreshBadgeCounts();
                renderWeeklyPlanner();
            });
        });

        let draggedId = null;
        container.querySelectorAll('.tf-week-task-card').forEach(card => {
            card.addEventListener('dragstart', (e) => {
                draggedId = card.dataset.taskId;
                e.dataTransfer.setData('text/plain', draggedId);
            });
        });
        container.querySelectorAll('.tf-week-col').forEach(col => {
            col.addEventListener('dragover', (e) => {
                e.preventDefault();
                col.classList.add('tf-drop-active');
            });
            col.addEventListener('dragleave', () => col.classList.remove('tf-drop-active'));
            col.addEventListener('drop', async (e) => {
                e.preventDefault();
                col.classList.remove('tf-drop-active');
                const taskId = e.dataTransfer.getData('text/plain') || draggedId;
                const targetDate = col.dataset.weekDate;
                if (!taskId || !targetDate) return;
                await TF.api.patch(`/api/tasks/${taskId}/reschedule?dueDate=${encodeURIComponent(targetDate)}`);
                TF.toast(`Task rescheduled to ${TF.formatDate(targetDate)}.`);
                TF.refreshBadgeCounts();
                renderWeeklyPlanner();
            });
        });
    }

    // ==================== 12. HABIT TRACKER & HEATMAP ====================
    async function renderHabits() {
        const dash = await TF.api.get('/api/habits');
        const container = document.getElementById('viewContainer');

        const mapByDate = {};
        dash.heatmap.forEach(d => { mapByDate[d.date] = d; });
        const today = new Date();
        today.setHours(0, 0, 0, 0);
        const startSun = new Date(today);
        startSun.setDate(today.getDate() - 139 - today.getDay());
        const weeks = [];
        const iso = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
        const cur = new Date(startSun);
        while (cur <= today) {
            const col = [];
            for (let i = 0; i < 7; i++) {
                const dateIso = iso(cur);
                const info = mapByDate[dateIso];
                const future = cur > today;
                col.push({ dateIso, info, future });
                cur.setDate(cur.getDate() + 1);
            }
            weeks.push(col);
        }

        const last7Dates = [];
        for (let i = 6; i >= 0; i--) {
            const d = new Date(today);
            d.setDate(today.getDate() - i);
            last7Dates.push({
                iso: iso(d),
                shortDay: d.toLocaleDateString(undefined, { weekday: 'narrow' })
            });
        }

        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Habit Tracker &amp; Streak System</h2>
                    <p class="text-secondary small mb-0">Build daily coding, reading, and fitness consistency with live streaks and a contribution heatmap.</p>
                </div>
                <div class="d-flex flex-wrap gap-2">
                    <button class="btn btn-outline-primary btn-sm" id="addStarterHabitsBtn"><i class="bi bi-stars me-1"></i>Load Starter Habits</button>
                    <button class="btn btn-primary btn-sm fw-semibold" id="newHabitBtn"><i class="bi bi-plus-lg me-1"></i>New Habit</button>
                </div>
            </div>

            <div class="row g-3 mb-3">
                ${statCard('Completed Today', `${dash.completedTodayCount} / ${dash.totalHabits}`, 'bi-check2-all', '#10b981')}
                ${statCard('Current Best Streak', `${dash.bestCurrentStreak} days`, 'bi-fire', '#f59e0b')}
                ${statCard('Longest Streak Ever', `${dash.bestLongestStreak} days`, 'bi-trophy', '#4f46e5')}
                ${statCard('Active Habits', dash.totalHabits, 'bi-repeat', '#0ea5e9')}
            </div>

            <div class="tf-card mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
                    <h6 class="fw-bold mb-0"><i class="bi bi-grid-3x3-gap me-2 text-success"></i>Daily Activity Heatmap (Last 20 Weeks)</h6>
                    <div class="d-flex align-items-center gap-1 tf-xs text-secondary">
                        <span>Less</span>
                        <span class="tf-heat-cell tf-heat-0"></span>
                        <span class="tf-heat-cell tf-heat-1"></span>
                        <span class="tf-heat-cell tf-heat-2"></span>
                        <span class="tf-heat-cell tf-heat-3"></span>
                        <span class="tf-heat-cell tf-heat-4"></span>
                        <span>More</span>
                    </div>
                </div>
                <div class="tf-heatmap-scroll">
                    <div class="tf-heatmap-cols">
                        ${weeks.map(col => `
                            <div class="tf-heatmap-week">
                                ${col.map(cell => {
                                    if (cell.future) return '<div class="tf-heat-cell" style="opacity:0.2;"></div>';
                                    const lvl = cell.info ? cell.info.level : 0;
                                    const done = cell.info ? cell.info.completedCount : 0;
                                    const tot = cell.info ? cell.info.totalHabits : dash.totalHabits;
                                    return `<div class="tf-heat-cell tf-heat-${lvl}" title="${cell.dateIso}: ${done}/${tot} habits completed"></div>`;
                                }).join('')}
                            </div>
                        `).join('')}
                    </div>
                </div>
            </div>

            ${dash.habits.length ? `
                <div class="row g-3">
                    ${dash.habits.map(h => `
                        <div class="col-lg-6">
                            <div class="tf-card h-100">
                                <div class="d-flex justify-content-between align-items-start gap-2 mb-2">
                                    <div class="d-flex align-items-center gap-2">
                                        <span class="tf-stat-icon" style="background:${TF.esc(h.color)}20;color:${TF.esc(h.color)};">
                                            <i class="bi ${TF.esc(h.icon)}"></i>
                                        </span>
                                        <div>
                                            <div class="fw-bold">${TF.esc(h.name)}</div>
                                            <div class="tf-xs text-secondary">${h.frequency} · Target ${h.targetPerWeek}d/week${h.description ? ` · ${TF.esc(h.description)}` : ''}</div>
                                        </div>
                                    </div>
                                    <div class="d-flex gap-1">
                                        <button class="btn btn-sm ${h.completedToday ? 'btn-success' : 'btn-outline-success'} js-habit-today" data-id="${h.id}">
                                            <i class="bi ${h.completedToday ? 'bi-check-circle-fill' : 'bi-circle'} me-1"></i>${h.completedToday ? 'Done Today' : 'Check Off'}
                                        </button>
                                        <button class="btn btn-sm btn-outline-secondary js-edit-habit" data-id="${h.id}"><i class="bi bi-pencil"></i></button>
                                        <button class="btn btn-sm btn-outline-danger js-del-habit" data-id="${h.id}"><i class="bi bi-trash"></i></button>
                                    </div>
                                </div>

                                <div class="d-flex flex-wrap gap-3 my-2 tf-xs">
                                    <span><i class="bi bi-fire text-warning me-1"></i>Current Streak: <strong>${h.currentStreak} days</strong></span>
                                    <span><i class="bi bi-trophy text-primary me-1"></i>Longest Streak: <strong>${h.longestStreak} days</strong></span>
                                </div>

                                <div class="d-flex align-items-center gap-1 my-2">
                                    <span class="tf-xs text-secondary me-1">Last 7d:</span>
                                    ${last7Dates.map(d => {
                                        const isDone = (h.recentCompletedDates || []).includes(d.iso);
                                        return `<button type="button" class="tf-habit-day-pill ${isDone ? 'done' : ''} js-habit-day"
                                            style="${isDone ? `background:${TF.esc(h.color)};` : ''}"
                                            data-id="${h.id}" data-date="${d.iso}" title="${d.iso}">${d.shortDay}</button>`;
                                    }).join('')}
                                </div>

                                <div class="row g-2 mt-1">
                                    <div class="col-6">
                                        <div class="d-flex justify-content-between tf-xs mb-1"><span>Weekly</span><span>${h.weeklyProgressPercent}%</span></div>
                                        <div class="progress" style="height:6px;"><div class="progress-bar" style="width:${h.weeklyProgressPercent}%;background:${TF.esc(h.color)};"></div></div>
                                    </div>
                                    <div class="col-6">
                                        <div class="d-flex justify-content-between tf-xs mb-1"><span>Monthly</span><span>${h.monthlyProgressPercent}%</span></div>
                                        <div class="progress" style="height:6px;"><div class="progress-bar bg-success" style="width:${h.monthlyProgressPercent}%;"></div></div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    `).join('')}
                </div>
            ` : `<div class="tf-card">${TF.emptyState({
                title: 'No habits tracked yet',
                subtitle: 'Load starter habits (DSA, Books, Exercise, Java) or create a custom daily habit.',
                illustration: 'habits',
                actionText: 'Create Custom Habit',
                actionId: 'emptyNewHabitBtn'
            })}</div>`}
        `;

        const emptyHabitBtn = document.getElementById('emptyNewHabitBtn');
        if (emptyHabitBtn) emptyHabitBtn.addEventListener('click', () => openHabitModal(null));

        document.getElementById('newHabitBtn').addEventListener('click', () => openHabitModal(null));
        document.getElementById('addStarterHabitsBtn').addEventListener('click', async () => {
            const res = await TF.api.post('/api/habits/starters');
            TF.toast(Array.isArray(res) && res.length ? `Added ${res.length} starter habit(s)!` : 'Starter habits are already in your list!');
            renderHabits();
        });
        container.querySelectorAll('.js-habit-today').forEach(btn => {
            btn.addEventListener('click', async () => {
                await TF.api.post(`/api/habits/${btn.dataset.id}/toggle`);
                renderHabits();
            });
        });
        container.querySelectorAll('.js-habit-day').forEach(btn => {
            btn.addEventListener('click', async () => {
                await TF.api.post(`/api/habits/${btn.dataset.id}/toggle?date=${encodeURIComponent(btn.dataset.date)}`);
                renderHabits();
            });
        });
        container.querySelectorAll('.js-edit-habit').forEach(btn => {
            btn.addEventListener('click', () => {
                const h = dash.habits.find(x => x.id === Number(btn.dataset.id));
                if (h) openHabitModal(h);
            });
        });
        container.querySelectorAll('.js-del-habit').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (await TF.confirm('Delete Habit', 'Delete this habit and all its check-in history?')) {
                    await TF.api.del(`/api/habits/${btn.dataset.id}`);
                    TF.toast('Habit deleted.', 'info');
                    renderHabits();
                }
            });
        });
    }

    function openHabitModal(habit) {
        document.getElementById('habitModalTitle').textContent = habit ? 'Edit Habit' : 'New Habit';
        document.getElementById('habitFormId').value = habit ? habit.id : '';
        document.getElementById('habitName').value = habit ? habit.name : '';
        document.getElementById('habitDescription').value = habit && habit.description ? habit.description : '';
        document.getElementById('habitFrequency').value = habit ? habit.frequency : 'DAILY';
        document.getElementById('habitTargetPerWeek').value = habit ? habit.targetPerWeek : 7;
        document.getElementById('habitColor').value = habit ? habit.color : '#10b981';
        document.getElementById('habitIcon').value = habit ? habit.icon : 'bi-code-square';
        bootstrap.Modal.getOrCreateInstance(document.getElementById('habitModal')).show();
    }

    // ==================== 13. TASK TEMPLATES ====================
    async function renderTemplates() {
        const templates = await TF.api.get('/api/templates');
        const todayIso = new Date().toISOString().slice(0, 10);
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Reusable Task Templates</h2>
                    <p class="text-secondary small mb-0">Standardize recurring workflows and launch pre-filled tasks with subtasks in one click.</p>
                </div>
                <button class="btn btn-primary btn-sm fw-semibold" id="newTemplateBtn"><i class="bi bi-plus-lg me-1"></i>New Template</button>
            </div>
            ${templates.length ? `
                <div class="row g-3">
                    ${templates.map(tpl => `
                        <div class="col-md-6 col-xl-4">
                            <div class="tf-card h-100 d-flex flex-column justify-content-between">
                                <div>
                                    <div class="d-flex justify-content-between align-items-start gap-2 mb-2">
                                        <div>
                                            <span class="tf-xs text-primary fw-semibold text-uppercase">${TF.esc(tpl.name)}</span>
                                            <h6 class="fw-bold mb-0 mt-1">${TF.esc(tpl.title)}</h6>
                                        </div>
                                        <div class="btn-group btn-group-sm">
                                            <button class="btn btn-outline-secondary js-edit-tpl" data-id="${tpl.id}"><i class="bi bi-pencil"></i></button>
                                            <button class="btn btn-outline-danger js-del-tpl" data-id="${tpl.id}"><i class="bi bi-trash"></i></button>
                                        </div>
                                    </div>
                                    <div class="d-flex flex-wrap gap-1 mb-2">
                                        <span class="badge tf-prio-${tpl.priority}">${tpl.priority}</span>
                                        ${tpl.categoryName ? `<span class="badge text-bg-light text-dark border">${TF.esc(tpl.categoryName)}</span>` : ''}
                                        ${tpl.recurrenceType !== 'NONE' ? `<span class="badge text-bg-info text-dark">${tpl.recurrenceType}</span>` : ''}
                                    </div>
                                    ${tpl.description ? `<p class="small text-secondary mb-2">${TF.esc(tpl.description)}</p>` : ''}
                                    ${(tpl.defaultSubtasks && tpl.defaultSubtasks.length) ? `<div class="tf-xs text-secondary mb-3"><i class="bi bi-list-check me-1"></i>Includes ${tpl.defaultSubtasks.length} default subtask(s)</div>` : ''}
                                </div>
                                <div class="d-flex gap-2 pt-2 border-top">
                                    <input type="date" class="form-control form-control-sm js-tpl-date" value="${todayIso}">
                                    <button class="btn btn-sm btn-primary flex-shrink-0 js-use-tpl" data-id="${tpl.id}"><i class="bi bi-play-fill me-1"></i>Use</button>
                                </div>
                            </div>
                        </div>
                    `).join('')}
                </div>
            ` : `<div class="tf-card">${TF.emptyState({
                title: 'No task templates yet',
                subtitle: 'Save reusable templates for study routines, code reviews, or weekly check-ins.',
                illustration: 'tasks',
                actionText: 'New Template',
                actionId: 'emptyNewTplBtn'
            })}</div>`}
        `;

        const emptyTplBtn = document.getElementById('emptyNewTplBtn');
        if (emptyTplBtn) emptyTplBtn.addEventListener('click', () => openTemplateModal(null));

        document.getElementById('newTemplateBtn').addEventListener('click', () => openTemplateModal(null));
        container.querySelectorAll('.js-edit-tpl').forEach(btn => {
            btn.addEventListener('click', () => {
                const tpl = templates.find(t => t.id === Number(btn.dataset.id));
                if (tpl) openTemplateModal(tpl);
            });
        });
        container.querySelectorAll('.js-del-tpl').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (await TF.confirm('Delete Template', 'Delete this task template?')) {
                    await TF.api.del(`/api/templates/${btn.dataset.id}`);
                    TF.toast('Template deleted.', 'info');
                    renderTemplates();
                }
            });
        });
        container.querySelectorAll('.js-use-tpl').forEach(btn => {
            btn.addEventListener('click', async () => {
                const dateInput = btn.closest('.d-flex').querySelector('.js-tpl-date');
                const dueDate = dateInput && dateInput.value ? `?dueDate=${encodeURIComponent(dateInput.value)}` : '';
                const created = await TF.api.post(`/api/templates/${btn.dataset.id}/create-task${dueDate}`);
                TF.toast(`Created task "${created.title}"!`);
                TF.refreshBadgeCounts();
            });
        });
    }

    async function openTemplateModal(tpl) {
        await TF.tasks.loadCategoriesCache();
        const cats = await TF.api.get('/api/categories');
        const sel = document.getElementById('tplCategory');
        sel.innerHTML = '<option value="">Uncategorized</option>' +
            cats.map(c => `<option value="${c.id}">${TF.esc(c.name)}</option>`).join('');

        document.getElementById('templateModalTitle').textContent = tpl ? 'Edit Task Template' : 'New Task Template';
        document.getElementById('templateFormId').value = tpl ? tpl.id : '';
        document.getElementById('tplName').value = tpl ? tpl.name : '';
        document.getElementById('tplTitle').value = tpl ? tpl.title : '';
        document.getElementById('tplDescription').value = tpl && tpl.description ? tpl.description : '';
        sel.value = tpl && tpl.categoryId ? String(tpl.categoryId) : '';
        document.getElementById('tplPriority').value = tpl ? tpl.priority : 'MEDIUM';
        document.getElementById('tplRecurrence').value = tpl ? tpl.recurrenceType : 'NONE';
        document.getElementById('tplInterval').value = tpl ? tpl.recurrenceInterval : 1;
        document.getElementById('tplSubtasks').value = tpl && Array.isArray(tpl.defaultSubtasks) ? tpl.defaultSubtasks.join('\n') : '';
        bootstrap.Modal.getOrCreateInstance(document.getElementById('templateModal')).show();
    }

    // ==================== 14. KANBAN BOARD ====================
    let kanbanPriorityFilter = '';

    async function renderKanban() {
        const params = new URLSearchParams({ page: '0', size: '200', sortBy: 'dueDate', sortDir: 'asc' });
        if (kanbanPriorityFilter) params.set('priority', kanbanPriorityFilter);
        const page = await TF.api.get(`/api/tasks?${params.toString()}`);
        const tasks = page.content || [];

        const columns = [
            { status: 'PENDING', title: 'To Do', accent: '#f59e0b', icon: 'bi-hourglass-split' },
            { status: 'IN_PROGRESS', title: 'In Progress', accent: '#0ea5e9', icon: 'bi-lightning-charge' },
            { status: 'ON_HOLD', title: 'On Hold', accent: '#94a3b8', icon: 'bi-pause-circle' },
            { status: 'COMPLETED', title: 'Done', accent: '#10b981', icon: 'bi-check2-circle' }
        ];

        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0">Kanban Board</h2>
                    <p class="text-secondary small mb-0">Drag &amp; drop tasks across stages to update workflow status in real time.</p>
                </div>
                <div class="d-flex flex-wrap align-items-center gap-2">
                    <select class="form-select form-select-sm" id="kanbanPrioFilter" style="width:150px;">
                        <option value="">All Priorities</option>
                        <option value="HIGH" ${kanbanPriorityFilter === 'HIGH' ? 'selected' : ''}>High Priority</option>
                        <option value="MEDIUM" ${kanbanPriorityFilter === 'MEDIUM' ? 'selected' : ''}>Medium Priority</option>
                        <option value="LOW" ${kanbanPriorityFilter === 'LOW' ? 'selected' : ''}>Low Priority</option>
                    </select>
                    <button class="btn btn-outline-secondary btn-sm" id="kanbanListViewBtn"><i class="bi bi-list-task me-1"></i>List View</button>
                    <button class="btn btn-primary btn-sm fw-semibold" id="kanbanAddTaskBtn"><i class="bi bi-plus-lg me-1"></i>Add Task</button>
                </div>
            </div>

            <div class="tf-kanban-board">
                ${columns.map(col => {
                    const colTasks = tasks.filter(t => t.status === col.status);
                    return `
                        <div class="tf-kanban-col" data-status="${col.status}">
                            <div class="d-flex justify-content-between align-items-center pb-2 mb-2 border-bottom">
                                <div class="d-flex align-items-center gap-2">
                                    <i class="bi ${col.icon}" style="color:${col.accent};"></i>
                                    <span class="fw-bold small">${col.title}</span>
                                </div>
                                <span class="badge rounded-pill text-bg-secondary">${colTasks.length}</span>
                            </div>
                            <div class="flex-grow-1">
                                ${colTasks.length ? colTasks.map(t => `
                                    <div class="tf-kanban-card" draggable="true" data-task-id="${t.id}">
                                        <div class="d-flex justify-content-between align-items-start gap-2 mb-1">
                                            <span class="badge tf-prio-${t.priority}" style="font-size:0.65rem;">${t.priority}</span>
                                            <div class="d-flex gap-1">
                                                ${t.overdue ? '<span class="badge text-bg-danger" style="font-size:0.65rem;">Overdue</span>' : ''}
                                                <button class="btn btn-link btn-sm text-danger p-0 js-kb-del" data-id="${t.id}" data-title="${TF.esc(t.title)}" title="Delete task"><i class="bi bi-trash"></i></button>
                                            </div>
                                        </div>
                                        <div class="fw-semibold small mb-1 js-kb-open ${t.status === 'COMPLETED' ? 'tf-task-title-done' : ''}" data-id="${t.id}" style="cursor:pointer;">${TF.esc(t.title)}</div>
                                        <div class="d-flex flex-wrap align-items-center gap-2 tf-xs text-secondary">
                                            ${t.categoryName ? `<span style="color:${TF.esc(t.categoryColor || '#6366f1')}">● ${TF.esc(t.categoryName)}</span>` : ''}
                                            ${t.dueDate ? `<span><i class="bi bi-calendar-event me-1"></i>${TF.formatDate(t.dueDate)}</span>` : ''}
                                            ${t.subtaskTotal ? `<span><i class="bi bi-list-check me-1"></i>${t.subtaskCompleted}/${t.subtaskTotal}</span>` : ''}
                                        </div>
                                    </div>
                                `).join('') : TF.emptyState({ title: `No ${col.title} tasks`, subtitle: 'Drag a card here', illustration: 'kanban' })}
                            </div>
                        </div>
                    `;
                }).join('')}
            </div>
        `;

        document.getElementById('kanbanPrioFilter').addEventListener('change', (e) => {
            kanbanPriorityFilter = e.target.value;
            renderKanban();
        });
        document.getElementById('kanbanListViewBtn').addEventListener('click', () => TF.navigateTo('tasks', { resetFilters: true }));
        document.getElementById('kanbanAddTaskBtn').addEventListener('click', () => TF.tasks.openTaskModal());

        container.querySelectorAll('.js-kb-open').forEach(el => {
            el.addEventListener('click', () => TF.tasks.openTaskDetail(Number(el.dataset.id)));
        });
        container.querySelectorAll('.js-kb-del').forEach(btn => {
            btn.addEventListener('click', async () => {
                const ok = await TF.confirm('Delete Task', `Are you sure you want to permanently delete "${btn.dataset.title}"?`);
                if (!ok) return;
                await TF.api.del(`/api/tasks/${btn.dataset.id}`);
                TF.toast('Task deleted permanently.', 'info');
                TF.refreshBadgeCounts();
                renderKanban();
            });
        });

        let draggedTaskId = null;
        container.querySelectorAll('.tf-kanban-card').forEach(card => {
            card.addEventListener('dragstart', (e) => {
                draggedTaskId = card.dataset.taskId;
                e.dataTransfer.setData('text/plain', draggedTaskId);
            });
        });
        container.querySelectorAll('.tf-kanban-col').forEach(col => {
            col.addEventListener('dragover', (e) => {
                e.preventDefault();
                col.classList.add('tf-drop-active');
            });
            col.addEventListener('dragleave', () => col.classList.remove('tf-drop-active'));
            col.addEventListener('drop', async (e) => {
                e.preventDefault();
                col.classList.remove('tf-drop-active');
                const id = e.dataTransfer.getData('text/plain') || draggedTaskId;
                const status = col.dataset.status;
                if (!id || !status) return;
                await TF.api.patch(`/api/tasks/${id}/status`, { status });
                TF.toast(`Moved task to ${status.replace('_', ' ')}!`);
                TF.refreshBadgeCounts();
                renderKanban();
            });
        });
    }

    // ==================== 15. AI PRODUCTIVITY ASSISTANT ====================
    async function renderAiAssistant() {
        const plans = await TF.api.get('/api/ai/plans');
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0"><i class="bi bi-stars text-primary me-2"></i>AI Study &amp; Productivity Assistant</h2>
                    <p class="text-secondary small mb-0">Describe your preparation goal in natural language to generate daily tasks, schedules, topics, and progress targets.</p>
                </div>
            </div>

            <div class="tf-card mb-3">
                <form id="aiGenerateForm" class="row g-2 align-items-end">
                    <div class="col-lg-7">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Your Learning or Preparation Goal *</label>
                        <input type="text" class="form-control" id="aiGoalPrompt" required minlength="4" maxlength="500"
                            placeholder="e.g. I want to prepare for my Java interview in 15 days">
                    </div>
                    <div class="col-6 col-lg-2">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Days (Auto/Override)</label>
                        <input type="number" class="form-control" id="aiDurationDays" min="3" max="60" placeholder="Auto">
                    </div>
                    <div class="col-6 col-lg-1">
                        <label class="form-label tf-xs fw-semibold text-secondary mb-1">Hrs/Day</label>
                        <input type="number" class="form-control" id="aiDailyHours" min="1" max="12" value="2">
                    </div>
                    <div class="col-lg-2 d-grid">
                        <button type="submit" class="btn btn-primary fw-semibold"><i class="bi bi-magic me-1"></i>Generate Plan</button>
                    </div>
                </form>
                <div class="d-flex flex-wrap gap-2 mt-2">
                    <span class="tf-xs text-secondary align-self-center">Try:</span>
                    <button type="button" class="btn btn-sm btn-outline-secondary py-0 tf-xs js-ai-preset" data-prompt="I want to prepare for my Java interview in 15 days.">Java Interview (15d)</button>
                    <button type="button" class="btn btn-sm btn-outline-secondary py-0 tf-xs js-ai-preset" data-prompt="Master DSA & LeetCode patterns in 12 days.">DSA Prep (12d)</button>
                    <button type="button" class="btn btn-sm btn-outline-secondary py-0 tf-xs js-ai-preset" data-prompt="Build Frontend React & UI mastery in 7 days.">Frontend Sprint (7d)</button>
                </div>
            </div>

            ${plans.length ? plans.map(plan => `
                <div class="tf-card mb-3">
                    <div class="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
                        <div>
                            <div class="d-flex flex-wrap align-items-center gap-2">
                                <h6 class="fw-bold mb-0">${TF.esc(plan.title)}</h6>
                                <span class="badge text-bg-primary">${TF.esc(plan.topic)}</span>
                                <span class="badge text-bg-light text-dark border">${plan.dailyHours}h / day</span>
                            </div>
                            <div class="tf-xs text-secondary mt-1">Goal: "${TF.esc(plan.goalPrompt)}"</div>
                        </div>
                        <div class="d-flex flex-wrap gap-2">
                            <button class="btn btn-sm btn-outline-primary js-ai-sync" data-id="${plan.id}"><i class="bi bi-calendar-plus me-1"></i>Sync to My Tasks</button>
                            <button class="btn btn-sm btn-outline-danger js-ai-del" data-id="${plan.id}"><i class="bi bi-trash"></i></button>
                        </div>
                    </div>
                    <div class="d-flex justify-content-between tf-xs mb-1">
                        <span>Progress: <strong>${plan.completedCount}</strong> / ${plan.totalItems} topics completed</span>
                        <span class="fw-bold text-primary">${plan.progressPercent}%</span>
                    </div>
                    <div class="progress mb-3" style="height:8px;border-radius:999px;">
                        <div class="progress-bar ${plan.progressPercent === 100 ? 'bg-success' : ''}" style="width:${plan.progressPercent}%;border-radius:999px;"></div>
                    </div>
                    <div class="table-responsive">
                        <table class="table table-sm align-middle mb-0">
                            <thead>
                                <tr class="tf-xs text-secondary">
                                    <th style="width:40px;">Done</th>
                                    <th style="width:110px;">Date</th>
                                    <th>Topic &amp; Daily Task</th>
                                    <th style="width:90px;">Target</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${plan.items.map(item => `
                                    <tr>
                                        <td>
                                            <input type="checkbox" class="form-check-input js-ai-toggle" data-plan-id="${plan.id}" data-item-id="${item.id}" ${item.completed ? 'checked' : ''}>
                                        </td>
                                        <td class="tf-xs text-secondary">${TF.formatDate(item.targetDate)}</td>
                                        <td>
                                            <div class="small fw-semibold ${item.completed ? 'tf-task-title-done' : ''}">${TF.esc(item.topic)}</div>
                                            <div class="tf-xs text-secondary">${TF.esc(item.dailyTask)} ${item.syncedTaskId ? '<span class="badge text-bg-success ms-1">Synced</span>' : ''}</div>
                                        </td>
                                        <td class="tf-xs fw-medium">${item.focusMinutes}m</td>
                                    </tr>
                                `).join('')}
                            </tbody>
                        </table>
                    </div>
                </div>
            `).join('') : `<div class="tf-card">${TF.emptyState({
                title: 'No AI study plans yet',
                subtitle: 'Enter a goal like "I want to prepare for my Java interview in 15 days" above to generate a structured roadmap.',
                illustration: 'tasks'
            })}</div>`}
        `;

        container.querySelectorAll('.js-ai-preset').forEach(btn => {
            btn.addEventListener('click', () => {
                document.getElementById('aiGoalPrompt').value = btn.dataset.prompt;
            });
        });

        document.getElementById('aiGenerateForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const durVal = document.getElementById('aiDurationDays').value;
            try {
                await TF.api.post('/api/ai/plans/generate', {
                    goalPrompt: document.getElementById('aiGoalPrompt').value.trim(),
                    durationDays: durVal ? Number(durVal) : null,
                    dailyHours: Number(document.getElementById('aiDailyHours').value || 2)
                });
                TF.toast('AI study plan generated!');
                renderAiAssistant();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        container.querySelectorAll('.js-ai-toggle').forEach(cb => {
            cb.addEventListener('change', async () => {
                await TF.api.post(`/api/ai/plans/${cb.dataset.planId}/items/${cb.dataset.itemId}/toggle`);
                renderAiAssistant();
            });
        });

        container.querySelectorAll('.js-ai-sync').forEach(btn => {
            btn.addEventListener('click', async () => {
                await TF.api.post(`/api/ai/plans/${btn.dataset.id}/sync-tasks`);
                TF.toast('Synced Day 1 → end date into My Tasks in chronological order!');
                TF.refreshBadgeCounts();
                renderAiAssistant();
            });
        });

        container.querySelectorAll('.js-ai-del').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (await TF.confirm('Delete Study Plan', 'Delete this AI-generated study plan permanently?')) {
                    await TF.api.del(`/api/ai/plans/${btn.dataset.id}`);
                    TF.toast('Study plan deleted.', 'info');
                    renderAiAssistant();
                }
            });
        });
    }

    // ==================== 16. TEAM COLLABORATION WORKSPACE ====================
    let activeTeamId = null;

    async function renderTeams() {
        const teams = await TF.api.get('/api/teams');
        if (teams.length && (!activeTeamId || !teams.some(t => t.id === activeTeamId))) {
            activeTeamId = teams[0].id;
        }
        const selected = teams.find(t => t.id === activeTeamId) || null;
        const container = document.getElementById('viewContainer');

        container.innerHTML = `
            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                <div>
                    <h2 class="h5 fw-bold mb-0"><i class="bi bi-people text-primary me-2"></i>Team Collaboration Workspace</h2>
                    <p class="text-secondary small mb-0">Create teams, invite members, assign tasks, discuss in comments, and share files securely.</p>
                </div>
            </div>

            <div class="row g-3 mb-3">
                <div class="col-lg-7">
                    <form id="createTeamForm" class="tf-card d-flex flex-wrap gap-2 align-items-end">
                        <div class="flex-grow-1" style="min-width:160px;">
                            <label class="form-label tf-xs fw-semibold text-secondary mb-1">Create New Team</label>
                            <input type="text" class="form-control form-control-sm" id="newTeamName" required maxlength="120" placeholder="Team name (e.g. Backend Engineering)">
                        </div>
                        <div class="flex-grow-1" style="min-width:160px;">
                            <label class="form-label tf-xs fw-semibold text-secondary mb-1">Description</label>
                            <input type="text" class="form-control form-control-sm" id="newTeamDesc" maxlength="400" placeholder="Optional mission statement">
                        </div>
                        <button type="submit" class="btn btn-primary btn-sm fw-semibold"><i class="bi bi-plus-lg me-1"></i>Create Team</button>
                    </form>
                </div>
                <div class="col-lg-5">
                    <form id="joinTeamForm" class="tf-card d-flex gap-2 align-items-end">
                        <div class="flex-grow-1">
                            <label class="form-label tf-xs fw-semibold text-secondary mb-1">Join Team With Invite Code</label>
                            <input type="text" class="form-control form-control-sm" id="joinInviteCode" required placeholder="e.g. TF-AB12CD">
                        </div>
                        <button type="submit" class="btn btn-outline-primary btn-sm fw-semibold">Join Team</button>
                    </form>
                </div>
            </div>

            ${teams.length ? `
                <div class="d-flex flex-wrap gap-2 mb-3">
                    ${teams.map(t => `
                        <button type="button" class="btn btn-sm ${t.id === selected?.id ? 'btn-primary' : 'btn-outline-secondary'} js-select-team" data-id="${t.id}">
                            ${TF.esc(t.name)} <span class="badge text-bg-light text-dark ms-1">${t.totalTasks}</span>
                        </button>
                    `).join('')}
                </div>
                ${selected ? renderSelectedTeamHtml(selected) : ''}
            ` : `<div class="tf-card">${TF.emptyState({
                title: 'No teams yet',
                subtitle: 'Create a collaborative workspace above or join an existing team with an invite code.',
                illustration: 'kanban'
            })}</div>`}
        `;

        document.getElementById('createTeamForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const created = await TF.api.post('/api/teams', {
                    name: document.getElementById('newTeamName').value.trim(),
                    description: document.getElementById('newTeamDesc').value.trim() || null
                });
                activeTeamId = created.id;
                TF.toast(`Team "${created.name}" created!`);
                renderTeams();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        document.getElementById('joinTeamForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                const joined = await TF.api.post('/api/teams/join', {
                    inviteCode: document.getElementById('joinInviteCode').value.trim()
                });
                activeTeamId = joined.id;
                TF.toast(`Joined "${joined.name}"!`);
                renderTeams();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });

        container.querySelectorAll('.js-select-team').forEach(btn => {
            btn.addEventListener('click', () => {
                activeTeamId = Number(btn.dataset.id);
                renderTeams();
            });
        });

        if (selected) bindSelectedTeamEvents(selected, container);
    }

    function renderSelectedTeamHtml(team) {
        const pct = team.totalTasks === 0 ? 0 : Math.round((team.completedTasks * 100) / team.totalTasks);
        return `
            <div class="tf-card mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-start gap-2">
                    <div>
                        <h5 class="fw-bold mb-1">${TF.esc(team.name)}</h5>
                        ${team.description ? `<p class="small text-secondary mb-2">${TF.esc(team.description)}</p>` : ''}
                        <div class="d-flex flex-wrap align-items-center gap-2 tf-xs">
                            <span class="badge text-bg-light text-dark border">Invite Code: <strong id="teamInviteText">${TF.esc(team.inviteCode)}</strong></span>
                            <button class="btn btn-sm btn-outline-secondary py-0 tf-xs" id="copyTeamCodeBtn">Copy Code</button>
                            <span class="text-secondary">${team.completedTasks}/${team.totalTasks} tasks done (${pct}%)</span>
                        </div>
                    </div>
                    ${team.owner ? `<button class="btn btn-sm btn-outline-danger" id="deleteTeamBtn"><i class="bi bi-trash me-1"></i>Delete Team</button>` : ''}
                </div>
            </div>

            <div class="row g-3">
                <div class="col-lg-8">
                    <div class="tf-card mb-3">
                        <h6 class="fw-bold mb-2">Assign Team Task</h6>
                        <form id="teamTaskForm" class="row g-2 align-items-end">
                            <div class="col-md-5">
                                <input type="text" class="form-control form-control-sm" id="ttTitle" required maxlength="200" placeholder="Task title...">
                            </div>
                            <div class="col-6 col-md-3">
                                <select class="form-select form-select-sm" id="ttAssignee">
                                    <option value="">Unassigned</option>
                                    ${team.members.map(m => `<option value="${m.userId}">${TF.esc(m.fullName)} (@${TF.esc(m.username)})</option>`).join('')}
                                </select>
                            </div>
                            <div class="col-6 col-md-2">
                                <select class="form-select form-select-sm" id="ttPriority">
                                    <option value="HIGH">High</option>
                                    <option value="MEDIUM" selected>Medium</option>
                                    <option value="LOW">Low</option>
                                </select>
                            </div>
                            <div class="col-md-2 d-grid">
                                <button type="submit" class="btn btn-primary btn-sm">Add</button>
                            </div>
                        </form>
                    </div>

                    <div class="tf-card">
                        <h6 class="fw-bold mb-3">Shared Tasks &amp; Discussion</h6>
                        ${team.tasks.length ? team.tasks.map(task => `
                            <div class="border rounded p-3 mb-2">
                                <div class="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-2">
                                    <div>
                                        <span class="fw-semibold ${task.status === 'COMPLETED' ? 'tf-task-title-done' : ''}">${TF.esc(task.title)}</span>
                                        <span class="badge tf-prio-${task.priority} ms-1">${task.priority}</span>
                                        <div class="tf-xs text-secondary mt-1">
                                            Created by ${TF.esc(task.createdByName)}
                                            ${task.assigneeName ? ` · Assigned to <strong>${TF.esc(task.assigneeName)}</strong>` : ' · Unassigned'}
                                        </div>
                                    </div>
                                    <select class="form-select form-select-sm js-tt-status" data-task-id="${task.id}" style="width:135px;">
                                        ${['PENDING', 'IN_PROGRESS', 'ON_HOLD', 'COMPLETED'].map(s => `<option value="${s}" ${task.status === s ? 'selected' : ''}>${s.replace('_', ' ')}</option>`).join('')}
                                    </select>
                                </div>
                                ${task.comments.length ? `
                                    <div class="bg-body-tertiary rounded p-2 mb-2">
                                        ${task.comments.map(c => `
                                            <div class="tf-xs mb-1"><strong>${TF.esc(c.authorName)}:</strong> ${TF.esc(c.content)}</div>
                                        `).join('')}
                                    </div>
                                ` : ''}
                                <form class="input-group input-group-sm js-tt-comment-form" data-task-id="${task.id}">
                                    <input type="text" class="form-control" required maxlength="2000" placeholder="Write a comment...">
                                    <button class="btn btn-outline-primary" type="submit">Comment</button>
                                </form>
                            </div>
                        `).join('') : TF.emptyState({ title: 'No shared tasks yet', subtitle: 'Create your first team task above.', illustration: 'tasks' })}
                    </div>
                </div>

                <div class="col-lg-4 d-flex flex-column gap-3">
                    <div class="tf-card">
                        <h6 class="fw-bold mb-2">Members (${team.members.length})</h6>
                        <form id="teamInviteForm" class="input-group input-group-sm mb-3">
                            <input type="text" class="form-control" id="inviteUserInput" required placeholder="Invite username or email">
                            <button class="btn btn-outline-primary" type="submit">Invite</button>
                        </form>
                        ${team.members.map(m => `
                            <div class="d-flex justify-content-between align-items-center py-1 border-bottom small">
                                <div>
                                    <div class="fw-semibold">${TF.esc(m.fullName)}</div>
                                    <div class="tf-xs text-secondary">@${TF.esc(m.username)}</div>
                                </div>
                                <span class="badge ${m.role === 'OWNER' ? 'text-bg-primary' : 'text-bg-secondary'}">${m.role}</span>
                            </div>
                        `).join('')}
                    </div>

                    <div class="tf-card">
                        <h6 class="fw-bold mb-2">Shared Files (${team.files.length})</h6>
                        <form id="teamFileForm" class="input-group input-group-sm mb-3">
                            <input type="file" class="form-control" id="teamFileInput" required>
                            <button class="btn btn-primary" type="submit">Share</button>
                        </form>
                        ${team.files.length ? team.files.map(f => `
                            <div class="d-flex justify-content-between align-items-center py-1 border-bottom small">
                                <div class="min-w-0">
                                    <div class="text-truncate fw-medium">${TF.esc(f.originalFilename)}</div>
                                    <div class="tf-xs text-secondary">${TF.esc(f.uploadedByName)} · ${Math.max(1, Math.round(f.fileSize / 1024))} KB</div>
                                </div>
                                <a href="/api/teams/${team.id}/files/${f.id}/download" class="btn btn-sm btn-outline-secondary ms-2"><i class="bi bi-download"></i></a>
                            </div>
                        `).join('') : '<div class="tf-xs text-secondary">No files shared yet.</div>'}
                    </div>
                </div>
            </div>
        `;
    }

    function bindSelectedTeamEvents(team, container) {
        const copyBtn = document.getElementById('copyTeamCodeBtn');
        if (copyBtn) {
            copyBtn.addEventListener('click', async () => {
                await navigator.clipboard?.writeText(team.inviteCode);
                TF.toast('Team invite code copied!');
            });
        }
        const delBtn = document.getElementById('deleteTeamBtn');
        if (delBtn) {
            delBtn.addEventListener('click', async () => {
                if (await TF.confirm('Delete Team', `Delete "${team.name}" and all shared tasks/files?`)) {
                    await TF.api.del(`/api/teams/${team.id}`);
                    activeTeamId = null;
                    TF.toast('Team deleted.', 'info');
                    renderTeams();
                }
            });
        }
        document.getElementById('teamInviteForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            try {
                await TF.api.post(`/api/teams/${team.id}/invite`, {
                    usernameOrEmail: document.getElementById('inviteUserInput').value.trim()
                });
                TF.toast('Member added to team!');
                renderTeams();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });
        document.getElementById('teamTaskForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const assigneeVal = document.getElementById('ttAssignee').value;
            try {
                await TF.api.post(`/api/teams/${team.id}/tasks`, {
                    title: document.getElementById('ttTitle').value.trim(),
                    assigneeId: assigneeVal ? Number(assigneeVal) : null,
                    priority: document.getElementById('ttPriority').value
                });
                TF.toast('Team task created!');
                renderTeams();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });
        container.querySelectorAll('.js-tt-status').forEach(sel => {
            sel.addEventListener('change', async () => {
                await TF.api.patch(`/api/teams/${team.id}/tasks/${sel.dataset.taskId}/status`, { status: sel.value });
                TF.toast('Team task status updated!');
                renderTeams();
            });
        });
        container.querySelectorAll('.js-tt-comment-form').forEach(form => {
            form.addEventListener('submit', async (e) => {
                e.preventDefault();
                const input = form.querySelector('input');
                await TF.api.post(`/api/teams/${team.id}/tasks/${form.dataset.taskId}/comments`, { content: input.value.trim() });
                renderTeams();
            });
        });
        document.getElementById('teamFileForm').addEventListener('submit', async (e) => {
            e.preventDefault();
            const input = document.getElementById('teamFileInput');
            if (!input.files.length) return;
            const fd = new FormData();
            fd.append('file', input.files[0]);
            try {
                await TF.api.post(`/api/teams/${team.id}/files`, fd);
                TF.toast('File shared with team!');
                renderTeams();
            } catch (err) {
                TF.toast(err.message, 'danger');
            }
        });
    }

    // ==================== 17. PRODUCTIVITY GAMIFICATION ====================
    async function renderGamification() {
        const g = await TF.api.get('/api/gamification');
        const container = document.getElementById('viewContainer');
        container.innerHTML = `
            <div class="tf-hero-card mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-3">
                    <div>
                        <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
                            <span class="badge text-bg-warning text-dark fw-bold"><i class="bi bi-trophy-fill me-1"></i>Level ${g.currentLevel}</span>
                            <span class="badge text-bg-primary">${TF.esc(g.rankTitle)}</span>
                            <span class="badge text-bg-light text-dark border">${g.unlockedBadgeCount} / ${g.totalBadgeCount} Badges</span>
                        </div>
                        <h2 class="h4 fw-bold mb-1">${g.totalXp} Total XP</h2>
                        <div class="small text-secondary">${g.levelProgressXp} / ${g.nextLevelXp} XP to Level ${g.currentLevel + 1}</div>
                    </div>
                    <div style="min-width:240px;flex:0 1 320px;">
                        <div class="d-flex justify-content-between tf-xs fw-semibold mb-1">
                            <span>Level Progress</span>
                            <span>${g.levelProgressPercent}%</span>
                        </div>
                        <div class="progress" style="height:12px;border-radius:999px;">
                            <div class="progress-bar bg-warning" style="width:${g.levelProgressPercent}%;border-radius:999px;"></div>
                        </div>
                    </div>
                </div>
            </div>

            <div class="row g-3 mb-3">
                ${statCard('Tasks Completed', g.tasksCompletedCount, 'bi-check2-circle', '#10b981')}
                ${statCard('Goals Achieved', g.goalsAchievedCount, 'bi-bullseye', '#4f46e5')}
                ${statCard('Current Streak', g.currentStreakDays + ' days', 'bi-fire', '#f59e0b')}
                ${statCard('Focus Minutes', g.focusMinutesTotal + 'm', 'bi-stopwatch', '#0ea5e9')}
            </div>

            <div class="tf-card mb-3">
                <h6 class="fw-bold mb-3"><i class="bi bi-lightning-charge-fill text-warning me-2"></i>Weekly Challenges</h6>
                <div class="row g-3">
                    ${g.weeklyChallenges.map(c => `
                        <div class="col-md-4">
                            <div class="border rounded p-3 h-100 ${c.completed ? 'border-success' : ''}">
                                <div class="d-flex justify-content-between align-items-start gap-2 mb-1">
                                    <div class="fw-bold small">${TF.esc(c.title)}</div>
                                    <span class="badge ${c.completed ? 'text-bg-success' : 'text-bg-warning text-dark'}">+${c.xpReward} XP</span>
                                </div>
                                <div class="tf-xs text-secondary mb-2">${TF.esc(c.description)}</div>
                                <div class="d-flex justify-content-between tf-xs mb-1">
                                    <span>${c.currentProgress} / ${c.targetProgress}</span>
                                    <span>${c.progressPercent}%</span>
                                </div>
                                <div class="progress" style="height:7px;">
                                    <div class="progress-bar ${c.completed ? 'bg-success' : ''}" style="width:${c.progressPercent}%;"></div>
                                </div>
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>

            <div class="tf-card">
                <h6 class="fw-bold mb-3"><i class="bi bi-award-fill text-primary me-2"></i>Achievement Badges</h6>
                <div class="row g-3">
                    ${g.achievements.map(a => `
                        <div class="col-md-6 col-xl-4">
                            <div class="border rounded p-3 h-100 d-flex align-items-start gap-3 ${a.unlocked ? '' : 'opacity-50'}">
                                <span class="tf-stat-icon" style="background:${a.unlocked ? 'rgba(245,158,11,0.16)' : 'var(--tf-surface-muted)'};color:${a.unlocked ? '#f59e0b' : 'var(--tf-text-muted)'};">
                                    <i class="bi ${TF.esc(a.icon)}"></i>
                                </span>
                                <div class="min-w-0">
                                    <div class="d-flex align-items-center gap-2">
                                        <span class="fw-bold small">${TF.esc(a.title)}</span>
                                        <span class="badge ${a.unlocked ? 'text-bg-success' : 'text-bg-secondary'}">+${a.xpReward} XP</span>
                                    </div>
                                    <div class="tf-xs text-secondary mt-1">${TF.esc(a.description)}</div>
                                    <div class="tf-xs mt-1 ${a.unlocked ? 'text-success fw-medium' : 'text-secondary'}">
                                        ${a.unlocked ? `<i class="bi bi-unlock-fill me-1"></i>Unlocked ${TF.formatDate(a.unlockedAt)}` : '<i class="bi bi-lock me-1"></i>Locked'}
                                    </div>
                                </div>
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    }

    TF.views = {
        renderDashboard,
        renderKanban,
        renderWeeklyPlanner,
        renderCategories,
        renderCalendar,
        renderTemplates,
        renderNotes,
        openNoteModal,
        renderHabits,
        renderAiAssistant,
        renderTeams,
        renderGamification,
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
