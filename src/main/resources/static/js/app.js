window.TaskFlow = window.TaskFlow || {};

(function (TF) {
    let currentView = 'dashboard';
    let currentUser = null;
    let badgePollId = null;

    const VIEW_TITLES = {
        dashboard: 'Dashboard',
        tasks: 'My Tasks',
        today: "Today's Tasks",
        upcoming: 'Upcoming Tasks',
        completed: 'Completed Tasks',
        kanban: 'Kanban Board',
        weekly: 'Weekly Planner',
        categories: 'Categories',
        calendar: 'Calendar',
        templates: 'Task Templates',
        notes: 'Notes',
        habits: 'Habit Tracker',
        'ai-assistant': 'AI Study Planner',
        teams: 'Team Workspace',
        gamification: 'Rewards & Achievements',
        analytics: 'Analytics',
        goals: 'Daily Goals',
        pomodoro: 'Pomodoro Focus',
        stopwatch: 'Stopwatch',
        notifications: 'Notifications',
        profile: 'My Profile',
        settings: 'Settings'
    };

    function renderSkeleton(view) {
        const container = document.getElementById('viewContainer');
        if (!container) return;
        const isChartView = view === 'dashboard' || view === 'analytics';
        container.innerHTML = `
            <div class="mb-3">
                <div class="tf-skeleton tf-skel-line mb-2" style="width:220px;height:22px;"></div>
                <div class="tf-skeleton tf-skel-line" style="width:340px;"></div>
            </div>
            <div class="row g-3 mb-3">
                ${[1, 2, 3, 4].map(() => '<div class="col-6 col-md-3"><div class="tf-skeleton tf-skel-card"></div></div>').join('')}
            </div>
            ${isChartView ? `
                <div class="row g-3 mb-3">
                    <div class="col-lg-8"><div class="tf-skeleton tf-skel-chart"></div></div>
                    <div class="col-lg-4"><div class="tf-skeleton tf-skel-chart"></div></div>
                </div>
            ` : `
                <div class="tf-card">
                    ${[1, 2, 3, 4, 5].map(() => '<div class="tf-skeleton tf-skel-line mb-3"></div>').join('')}
                </div>
            `}
        `;
    }

    function applyTheme(theme) {
        const mode = (theme === 'DARK' || theme === 'dark') ? 'dark' : 'light';
        document.documentElement.setAttribute('data-bs-theme', mode);
        const icon = document.getElementById('themeToggleIcon');
        if (icon) {
            icon.className = mode === 'dark' ? 'bi bi-sun' : 'bi bi-moon-stars';
        }
    }

    function updateUserSidebar(user) {
        currentUser = user;
        const displayName = user.fullName || user.username;
        const initial = (displayName || 'U').charAt(0).toUpperCase();
        document.getElementById('sidebarUserName').textContent = displayName;
        document.getElementById('sidebarUserEmail').textContent = user.email;
        document.getElementById('sidebarAvatar').textContent = initial;
        const topName = document.getElementById('topbarUserName');
        const topAv = document.getElementById('topbarAvatar');
        const ddName = document.getElementById('ddFullName');
        const ddEmail = document.getElementById('ddEmail');
        if (topName) topName.textContent = displayName.split(' ')[0];
        if (topAv) topAv.textContent = initial;
        if (ddName) ddName.textContent = displayName;
        if (ddEmail) ddEmail.textContent = user.email;
    }

    async function refreshBadgeCounts() {
        try {
            const res = await TF.api.get('/api/notifications/unread-count', { skipAuthRedirect: true });
            const count = res.count || 0;
            ['sidebarNotifBadge', 'topbarNotifDot'].forEach(id => {
                const el = document.getElementById(id);
                if (!el) return;
                el.textContent = count > 99 ? '99+' : String(count);
                el.classList.toggle('d-none', count === 0);
            });
            const g = await TF.api.get('/api/gamification', { skipAuthRedirect: true }).catch(() => null);
            const xpLabel = document.getElementById('topbarXpLabel');
            if (g && xpLabel) {
                xpLabel.textContent = `Lv ${g.currentLevel} · ${g.totalXp} XP`;
            }
        } catch (_) {
        }
    }

    function setDesktopSidebarHidden(hidden) {
        const shell = document.getElementById('appShell');
        shell.classList.toggle('tf-sidebar-hidden', hidden);
        localStorage.setItem('tf_sidebar_hidden', hidden ? '1' : '0');
        const toggleIcon = document.querySelector('#sidebarToggleBtn i');
        if (toggleIcon) {
            toggleIcon.className = hidden ? 'bi bi-layout-sidebar-inset' : 'bi bi-layout-sidebar';
        }
    }

    function toggleSidebar() {
        const isMobile = window.innerWidth < 992;
        if (isMobile) {
            const sb = document.getElementById('sidebar');
            const open = !sb.classList.contains('show');
            sb.classList.toggle('show', open);
            document.getElementById('sidebarBackdrop').classList.toggle('d-none', !open);
        } else {
            const shell = document.getElementById('appShell');
            setDesktopSidebarHidden(!shell.classList.contains('tf-sidebar-hidden'));
        }
    }

    function closeMobileSidebar() {
        document.getElementById('sidebar').classList.remove('show');
        document.getElementById('sidebarBackdrop').classList.add('d-none');
    }

    async function navigateTo(view, opts = {}) {
        currentView = view;
        document.getElementById('pageTitle').textContent = VIEW_TITLES[view] || 'TaskFlow';
        const activeSidebarNav = ['today', 'upcoming', 'completed'].includes(view)
            ? 'tasks'
            : (view === 'weekly' ? 'calendar' : (view === 'stopwatch' ? 'pomodoro' : view));
        document.querySelectorAll('.tf-nav-item[data-nav]').forEach(btn => {
            btn.classList.toggle('active', btn.dataset.nav === activeSidebarNav);
        });
        closeMobileSidebar();
        renderSkeleton(view);

        try {
            switch (view) {
                case 'dashboard': await TF.views.renderDashboard(); break;
                case 'tasks': await TF.tasks.renderTasksView('tasks', opts); break;
                case 'today': await TF.tasks.renderTasksView('today', opts); break;
                case 'upcoming': await TF.tasks.renderTasksView('upcoming', opts); break;
                case 'completed': await TF.tasks.renderTasksView('completed', opts); break;
                case 'kanban': await TF.views.renderKanban(); break;
                case 'weekly': await TF.views.renderWeeklyPlanner(); break;
                case 'categories': await TF.views.renderCategories(); break;
                case 'calendar': await TF.views.renderCalendar(); break;
                case 'templates': await TF.views.renderTemplates(); break;
                case 'notes': await TF.views.renderNotes(); break;
                case 'habits': await TF.views.renderHabits(); break;
                case 'ai-assistant': await TF.views.renderAiAssistant(); break;
                case 'teams': await TF.views.renderTeams(); break;
                case 'gamification': await TF.views.renderGamification(); break;
                case 'analytics': await TF.views.renderAnalytics(); break;
                case 'goals': await TF.views.renderDailyGoals(); break;
                case 'pomodoro': await TF.views.renderPomodoro(); break;
                case 'stopwatch': await TF.views.renderStopwatch(); break;
                case 'notifications': await TF.views.renderNotifications(); break;
                case 'profile': await TF.views.renderProfile(); break;
                case 'settings': await TF.views.renderSettings(); break;
                default: await TF.views.renderDashboard();
            }
        } catch (err) {
            TF.toast(err.message, 'danger');
        }
    }

    async function enterApp(user) {
        updateUserSidebar(user);
        document.getElementById('authScreen').classList.add('d-none');
        document.getElementById('appShell').classList.remove('d-none');

        let startView = 'dashboard';
        try {
            const pref = await TF.api.get('/api/profile/preferences');
            applyTheme(pref.theme);
            if (pref.defaultView && VIEW_TITLES[pref.defaultView]) {
                startView = pref.defaultView;
            }
        } catch (_) {
            applyTheme('LIGHT');
        }

        await refreshBadgeCounts();
        clearInterval(badgePollId);
        badgePollId = setInterval(refreshBadgeCounts, 30000);
        await navigateTo(startView);
    }

    function onSessionExpired() {
        currentUser = null;
        clearInterval(badgePollId);
        document.getElementById('appShell').classList.add('d-none');
        document.getElementById('authScreen').classList.remove('d-none');
    }

    async function bootstrapApp() {
        TF.auth.initAuth();
        TF.tasks.initTaskForm();
        TF.views.initSharedModals();

        document.querySelectorAll('[data-nav]').forEach(el => {
            el.addEventListener('click', (e) => {
                e.preventDefault();
                navigateTo(el.dataset.nav, { resetStatus: el.dataset.nav === 'tasks' });
            });
        });

        document.getElementById('quickAddTaskBtn').addEventListener('click', () => TF.tasks.openTaskModal());
        document.getElementById('topbarNotifBtn').addEventListener('click', () => navigateTo('notifications'));
        const topbarXpBtn = document.getElementById('topbarXpBtn');
        if (topbarXpBtn) topbarXpBtn.addEventListener('click', () => navigateTo('gamification'));

        document.getElementById('sidebarToggleBtn').addEventListener('click', toggleSidebar);
        document.getElementById('sidebarCloseBtn').addEventListener('click', closeMobileSidebar);
        document.getElementById('sidebarBackdrop').addEventListener('click', closeMobileSidebar);

        if (localStorage.getItem('tf_sidebar_hidden') === '1') {
            setDesktopSidebarHidden(true);
        }

        // User Profile Dropdown actions & Shortcuts Modal
        document.querySelectorAll('[data-dd-nav]').forEach(btn => {
            btn.addEventListener('click', () => navigateTo(btn.dataset.ddNav));
        });
        const openShortcuts = () => bootstrap.Modal.getOrCreateInstance(document.getElementById('shortcutsModal')).show();
        const shortcutsHelpBtn = document.getElementById('shortcutsHelpBtn');
        const ddShortcutsBtn = document.getElementById('ddShortcutsBtn');
        if (shortcutsHelpBtn) shortcutsHelpBtn.addEventListener('click', openShortcuts);
        if (ddShortcutsBtn) ddShortcutsBtn.addEventListener('click', openShortcuts);

        const topbarLogoutBtn = document.getElementById('topbarLogoutBtn');
        if (topbarLogoutBtn) {
            topbarLogoutBtn.addEventListener('click', () => document.getElementById('logoutBtn')?.click());
        }

        // Global Search Bar
        initGlobalSearch();

        // Global Keyboard Shortcuts
        document.addEventListener('keydown', (e) => {
            const shell = document.getElementById('appShell');
            if (!shell || shell.classList.contains('d-none')) return;

            const key = e.key.toLowerCase();
            if ((e.ctrlKey || e.metaKey) && key === 'b') {
                e.preventDefault();
                toggleSidebar();
                return;
            }
            if ((e.ctrlKey || e.metaKey) && key === 'k') {
                e.preventDefault();
                const gs = document.getElementById('globalSearchInput');
                if (gs) { gs.focus(); gs.select(); }
                return;
            }

            const activeTag = document.activeElement ? document.activeElement.tagName.toLowerCase() : '';
            const isTyping = ['input', 'textarea', 'select'].includes(activeTag) || document.activeElement?.isContentEditable;
            if (isTyping) {
                if (e.key === 'Escape' && document.activeElement?.id === 'globalSearchInput') {
                    document.getElementById('globalSearchResults').classList.add('d-none');
                    document.activeElement.blur();
                }
                return;
            }
            if (document.querySelector('.modal.show')) return;

            if (e.key === '/' && !e.ctrlKey && !e.metaKey) {
                e.preventDefault();
                const gs = document.getElementById('globalSearchInput');
                if (gs) gs.focus();
            } else if (e.key === '?') {
                e.preventDefault();
                openShortcuts();
            } else if (!e.ctrlKey && !e.metaKey && !e.altKey) {
                if (key === 'n' && !e.shiftKey) {
                    e.preventDefault();
                    TF.tasks.openTaskModal();
                } else if (key === 'n' && e.shiftKey) {
                    e.preventDefault();
                    if (TF.views.openNoteModal) TF.views.openNoteModal(null);
                } else if (key === 'd' && e.shiftKey) {
                    e.preventDefault();
                    navigateTo('dashboard');
                } else if (key === 't' && e.shiftKey) {
                    e.preventDefault();
                    navigateTo('tasks');
                } else if (key === 'k' && e.shiftKey) {
                    e.preventDefault();
                    navigateTo('kanban');
                } else if (key === 'h' && e.shiftKey) {
                    e.preventDefault();
                    navigateTo('habits');
                } else if (key === 'p' && e.shiftKey) {
                    e.preventDefault();
                    navigateTo('pomodoro');
                }
            }
        });

        document.getElementById('themeToggleBtn').addEventListener('click', async () => {
            const isDark = document.documentElement.getAttribute('data-bs-theme') === 'dark';
            const nextTheme = isDark ? 'LIGHT' : 'DARK';
            applyTheme(nextTheme);
            if (currentUser) {
                try {
                    const pref = await TF.api.get('/api/profile/preferences');
                    pref.theme = nextTheme;
                    await TF.api.put('/api/profile/preferences', pref);
                } catch (_) {
                }
            }
        });

        try {
            await TF.api.get('/api/auth/csrf', { skipAuthRedirect: true });
            const session = await TF.api.get('/api/auth/session', { skipAuthRedirect: true });
            if (session && session.authenticated && session.user) {
                await enterApp(session.user);
            } else {
                onSessionExpired();
            }
        } catch (_) {
            onSessionExpired();
        }
    }

    function initGlobalSearch() {
        const input = document.getElementById('globalSearchInput');
        const resultsEl = document.getElementById('globalSearchResults');
        const wrap = document.getElementById('globalSearchWrap');
        if (!input || !resultsEl) return;

        let debounceTimer = null;
        const runSearch = async (query) => {
            const q = query.trim();
            if (!q) {
                resultsEl.classList.add('d-none');
                resultsEl.innerHTML = '';
                return;
            }
            resultsEl.classList.remove('d-none');
            resultsEl.innerHTML = '<div class="p-3 text-center small text-secondary"><span class="spinner-border spinner-border-sm me-2"></span>Searching workspace...</div>';
            try {
                const [taskPage, notes, cats, habitDash, templates] = await Promise.all([
                    TF.api.get(`/api/tasks?search=${encodeURIComponent(q)}&size=5`),
                    TF.api.get(`/api/notes?query=${encodeURIComponent(q)}`),
                    TF.api.get('/api/categories'),
                    TF.api.get('/api/habits'),
                    TF.api.get('/api/templates')
                ]);
                const ql = q.toLowerCase();
                const matchedCats = cats.filter(c => c.name.toLowerCase().includes(ql)).slice(0, 3);
                const matchedHabits = (habitDash.habits || []).filter(h => h.name.toLowerCase().includes(ql)).slice(0, 3);
                const matchedTemplates = templates.filter(t => t.name.toLowerCase().includes(ql) || t.title.toLowerCase().includes(ql)).slice(0, 3);
                const tasks = taskPage.content || [];
                const matchedNotes = notes.slice(0, 4);

                const itemsHtml = [
                    ...tasks.map(t => `
                        <div class="tf-search-item js-gs-item" data-kind="task" data-id="${t.id}">
                            <div class="min-w-0">
                                <div class="small fw-semibold text-truncate"><i class="bi bi-check2-square text-primary me-2"></i>${TF.esc(t.title)}</div>
                                <div class="tf-xs text-secondary">${t.priority}${t.dueDate ? ` · Due ${TF.formatDate(t.dueDate)}` : ''}</div>
                            </div>
                            <span class="badge text-bg-light text-dark border">Task</span>
                        </div>
                    `),
                    ...matchedNotes.map(n => `
                        <div class="tf-search-item js-gs-item" data-kind="note" data-id="${n.id}">
                            <div class="min-w-0">
                                <div class="small fw-semibold text-truncate"><i class="bi bi-journal-text text-warning me-2"></i>${TF.esc(n.title)}</div>
                                <div class="tf-xs text-secondary text-truncate">${TF.esc((n.content || '').slice(0, 60))}</div>
                            </div>
                            <span class="badge text-bg-light text-dark border">Note</span>
                        </div>
                    `),
                    ...matchedCats.map(c => `
                        <div class="tf-search-item js-gs-item" data-kind="category" data-id="${c.id}">
                            <div class="small fw-semibold text-truncate"><i class="bi bi-tag me-2" style="color:${TF.esc(c.color)}"></i>${TF.esc(c.name)}</div>
                            <span class="badge text-bg-light text-dark border">Category</span>
                        </div>
                    `),
                    ...matchedHabits.map(h => `
                        <div class="tf-search-item js-gs-item" data-kind="habit" data-id="${h.id}">
                            <div class="small fw-semibold text-truncate"><i class="bi ${TF.esc(h.icon)} text-success me-2"></i>${TF.esc(h.name)}</div>
                            <span class="badge text-bg-light text-dark border">Habit</span>
                        </div>
                    `),
                    ...matchedTemplates.map(t => `
                        <div class="tf-search-item js-gs-item" data-kind="template" data-id="${t.id}">
                            <div class="small fw-semibold text-truncate"><i class="bi bi-file-earmark-plus text-info me-2"></i>${TF.esc(t.name)}</div>
                            <span class="badge text-bg-light text-dark border">Template</span>
                        </div>
                    `)
                ].join('');

                resultsEl.innerHTML = itemsHtml
                    ? `${itemsHtml}
                       <div class="tf-search-item bg-body-tertiary justify-content-center small fw-semibold text-primary" id="gsViewAllTasksBtn">
                           Search "${TF.esc(q)}" in My Tasks <i class="bi bi-arrow-right ms-1"></i>
                       </div>`
                    : `<div class="p-3">${TF.emptyState({ title: `No matches for "${q}"`, subtitle: 'Try a different keyword across tasks, notes, categories, or habits.', illustration: 'search' })}</div>`;

                resultsEl.querySelectorAll('.js-gs-item').forEach(row => {
                    row.addEventListener('click', () => {
                        resultsEl.classList.add('d-none');
                        const kind = row.dataset.kind;
                        const id = Number(row.dataset.id);
                        if (kind === 'task') TF.tasks.openTaskDetail(id);
                        else if (kind === 'note') navigateTo('notes');
                        else if (kind === 'category') navigateTo('tasks', { categoryId: id, page: 0, resetStatus: true });
                        else if (kind === 'habit') navigateTo('habits');
                        else if (kind === 'template') navigateTo('templates');
                    });
                });
                const allBtn = document.getElementById('gsViewAllTasksBtn');
                if (allBtn) {
                    allBtn.addEventListener('click', () => {
                        resultsEl.classList.add('d-none');
                        navigateTo('tasks', { resetFilters: true, search: q });
                    });
                }
            } catch (err) {
                resultsEl.innerHTML = `<div class="p-3 small text-danger">${TF.esc(err.message)}</div>`;
            }
        };

        input.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            debounceTimer = setTimeout(() => runSearch(input.value), 220);
        });
        input.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && input.value.trim()) {
                e.preventDefault();
                resultsEl.classList.add('d-none');
                navigateTo('tasks', { resetFilters: true, search: input.value.trim() });
            }
        });
        document.addEventListener('click', (e) => {
            if (wrap && !wrap.contains(e.target)) {
                resultsEl.classList.add('d-none');
            }
        });
    }

    TF.applyTheme = applyTheme;
    TF.updateUserSidebar = updateUserSidebar;
    TF.refreshBadgeCounts = refreshBadgeCounts;
    TF.navigateTo = navigateTo;
    TF.refreshActiveView = () => navigateTo(currentView);
    TF.getCurrentView = () => currentView;
    TF.getCurrentUser = () => currentUser;
    TF.enterApp = enterApp;
    TF.onSessionExpired = onSessionExpired;

    document.addEventListener('DOMContentLoaded', bootstrapApp);
})(window.TaskFlow);
