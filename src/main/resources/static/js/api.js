window.TaskFlow = window.TaskFlow || {};

(function (TF) {
    let activeRequests = 0;

    function setLoading(isLoading) {
        activeRequests += isLoading ? 1 : -1;
        if (activeRequests < 0) activeRequests = 0;
        const loader = document.getElementById('globalLoader');
        if (loader) {
            loader.classList.toggle('d-none', activeRequests === 0);
        }
    }

    function getCookie(name) {
        const prefix = name + '=';
        const parts = document.cookie.split(';');
        for (const raw of parts) {
            const c = raw.trim();
            if (c.startsWith(prefix)) {
                return decodeURIComponent(c.substring(prefix.length));
            }
        }
        return null;
    }

    async function ensureCsrfToken() {
        let token = getCookie('XSRF-TOKEN');
        if (!token) {
            await fetch('/api/auth/csrf', { credentials: 'same-origin' });
            token = getCookie('XSRF-TOKEN');
        }
        return token;
    }

    async function request(url, options = {}) {
        const method = (options.method || 'GET').toUpperCase();
        const isMutating = !['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method);
        const isMultipart = options.body instanceof FormData;

        const headers = { ...(options.headers || {}) };
        if (!isMultipart && options.body && !headers['Content-Type']) {
            headers['Content-Type'] = 'application/json';
        }
        if (isMutating) {
            const csrf = await ensureCsrfToken();
            if (csrf) {
                headers['X-XSRF-TOKEN'] = csrf;
            }
        }

        setLoading(true);
        try {
            const response = await fetch(url, {
                ...options,
                method,
                headers,
                credentials: 'same-origin'
            });

            if (response.status === 401 && !options.skipAuthRedirect) {
                TF.onSessionExpired();
                throw new Error('Your session has expired. Please sign in again.');
            }

            if (options.rawResponse) {
                if (!response.ok) {
                    const errBody = await response.json().catch(() => ({}));
                    throw new Error(errBody.message || `Request failed (${response.status})`);
                }
                return response;
            }

            const contentType = response.headers.get('content-type') || '';
            const payload = contentType.includes('application/json')
                ? await response.json()
                : await response.text();

            if (!response.ok) {
                const msg = (payload && payload.message) ? payload.message : `Request failed (${response.status})`;
                throw new Error(msg);
            }
            return payload;
        } finally {
            setLoading(false);
        }
    }

    function showToast(message, variant = 'success', customTitle = null) {
        const container = document.getElementById('toastContainer');
        if (!container) return;

        const metaMap = {
            success: { icon: 'bi-check-circle-fill', color: '#10b981', title: 'Success' },
            danger: { icon: 'bi-x-octagon-fill', color: '#ef4444', title: 'Error' },
            warning: { icon: 'bi-exclamation-triangle-fill', color: '#f59e0b', title: 'Attention' },
            info: { icon: 'bi-info-circle-fill', color: '#4f46e5', title: 'Notice' }
        };
        const meta = metaMap[variant] || metaMap.info;
        const titleText = customTitle || meta.title;

        const el = document.createElement('div');
        el.className = 'toast tf-toast border-0 shadow-sm';
        el.style.setProperty('--tf-toast-accent', meta.color);
        el.setAttribute('role', 'alert');
        el.setAttribute('aria-live', variant === 'danger' ? 'assertive' : 'polite');
        el.innerHTML = `
            <div class="d-flex align-items-start gap-2 p-3">
                <i class="bi ${meta.icon} fs-5 flex-shrink-0" style="color:${meta.color};margin-top:1px;"></i>
                <div class="flex-grow-1 min-w-0">
                    <div class="fw-bold small">${escapeHtml(titleText)}</div>
                    <div class="small text-secondary">${escapeHtml(message)}</div>
                </div>
                <button type="button" class="btn-close flex-shrink-0" data-bs-dismiss="toast" aria-label="Close"></button>
            </div>
        `;
        container.appendChild(el);
        if (window.bootstrap && window.bootstrap.Toast) {
            const toast = new window.bootstrap.Toast(el, { delay: variant === 'danger' ? 4800 : 3400 });
            toast.show();
            el.addEventListener('hidden.bs.toast', () => el.remove());
        } else {
            el.classList.add('show');
            setTimeout(() => el.remove(), 3500);
        }
    }

    function emptyState({
        title = 'Nothing here yet',
        subtitle = '',
        illustration = 'tasks',
        actionText = '',
        actionId = ''
    } = {}) {
        const svgs = {
            tasks: `<svg width="96" height="72" viewBox="0 0 96 72" fill="none" xmlns="http://www.w3.org/2000/svg"><rect x="14" y="10" width="68" height="52" rx="10" fill="currentColor" fill-opacity="0.06" stroke="currentColor" stroke-opacity="0.22" stroke-width="2"/><path d="M27 28l5 5 10-10" stroke="#10b981" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/><rect x="47" y="25" width="24" height="5" rx="2.5" fill="currentColor" fill-opacity="0.22"/><circle cx="32" cy="46" r="4" stroke="currentColor" stroke-opacity="0.3" stroke-width="2"/><rect x="47" y="43" width="18" height="5" rx="2.5" fill="currentColor" fill-opacity="0.16"/></svg>`,
            kanban: `<svg width="96" height="72" viewBox="0 0 96 72" fill="none" xmlns="http://www.w3.org/2000/svg"><rect x="10" y="14" width="22" height="44" rx="5" fill="currentColor" fill-opacity="0.07" stroke="currentColor" stroke-opacity="0.2"/><rect x="37" y="14" width="22" height="32" rx="5" fill="currentColor" fill-opacity="0.07" stroke="currentColor" stroke-opacity="0.2"/><rect x="64" y="14" width="22" height="38" rx="5" fill="#10b981" fill-opacity="0.12" stroke="#10b981" stroke-opacity="0.35"/></svg>`,
            habits: `<svg width="96" height="72" viewBox="0 0 96 72" fill="none" xmlns="http://www.w3.org/2000/svg"><rect x="14" y="16" width="14" height="14" rx="3" fill="#9be9a8"/><rect x="32" y="16" width="14" height="14" rx="3" fill="#40c463"/><rect x="50" y="16" width="14" height="14" rx="3" fill="#30a14e"/><rect x="68" y="16" width="14" height="14" rx="3" fill="#216e39"/><rect x="14" y="34" width="14" height="14" rx="3" fill="currentColor" fill-opacity="0.12"/><rect x="32" y="34" width="14" height="14" rx="3" fill="#40c463"/><rect x="50" y="34" width="14" height="14" rx="3" fill="currentColor" fill-opacity="0.12"/><rect x="68" y="34" width="14" height="14" rx="3" fill="#30a14e"/></svg>`,
            notes: `<svg width="96" height="72" viewBox="0 0 96 72" fill="none" xmlns="http://www.w3.org/2000/svg"><rect x="20" y="8" width="56" height="56" rx="10" fill="#f59e0b" fill-opacity="0.12" stroke="#f59e0b" stroke-opacity="0.35" stroke-width="2"/><rect x="31" y="23" width="34" height="5" rx="2.5" fill="currentColor" fill-opacity="0.25"/><rect x="31" y="34" width="26" height="5" rx="2.5" fill="currentColor" fill-opacity="0.18"/><rect x="31" y="45" width="20" height="5" rx="2.5" fill="currentColor" fill-opacity="0.14"/></svg>`,
            search: `<svg width="96" height="72" viewBox="0 0 96 72" fill="none" xmlns="http://www.w3.org/2000/svg"><circle cx="43" cy="33" r="17" fill="currentColor" fill-opacity="0.06" stroke="currentColor" stroke-opacity="0.3" stroke-width="2.5"/><path d="M56 46l13 13" stroke="currentColor" stroke-opacity="0.35" stroke-width="3" stroke-linecap="round"/></svg>`,
            bell: `<svg width="96" height="72" viewBox="0 0 96 72" fill="none" xmlns="http://www.w3.org/2000/svg"><path d="M48 16c-9.9 0-18 8.1-18 18v11l-5 7h46l-5-7V34c0-9.9-8.1-18-18-18z" fill="currentColor" fill-opacity="0.08" stroke="currentColor" stroke-opacity="0.28" stroke-width="2"/><circle cx="48" cy="57" r="4" fill="currentColor" fill-opacity="0.3"/></svg>`
        };
        const svg = svgs[illustration] || svgs.tasks;
        return `
            <div class="tf-empty py-4">
                <div class="tf-empty-svg mb-2">${svg}</div>
                <div class="fw-semibold mb-1">${escapeHtml(title)}</div>
                ${subtitle ? `<div class="small text-secondary mb-3">${escapeHtml(subtitle)}</div>` : ''}
                ${actionText && actionId ? `<button class="btn btn-sm btn-primary fw-semibold" id="${escapeHtml(actionId)}"><i class="bi bi-plus-lg me-1"></i>${escapeHtml(actionText)}</button>` : ''}
            </div>
        `;
    }

    function confirmAction(title, message, confirmText = 'Delete', btnClass = 'btn-danger') {
        return new Promise((resolve) => {
            const modalEl = document.getElementById('confirmModal');
            document.getElementById('confirmModalTitle').textContent = title;
            document.getElementById('confirmModalMessage').textContent = message;
            const actionBtn = document.getElementById('confirmModalActionBtn');
            actionBtn.textContent = confirmText;
            actionBtn.className = `btn btn-sm ${btnClass}`;

            const modal = bootstrap.Modal.getOrCreateInstance(modalEl);
            let decided = false;

            const cleanup = () => {
                actionBtn.removeEventListener('click', onConfirm);
                modalEl.removeEventListener('hidden.bs.modal', onHidden);
            };
            const onConfirm = () => {
                decided = true;
                cleanup();
                modal.hide();
                resolve(true);
            };
            const onHidden = () => {
                if (!decided) {
                    cleanup();
                    resolve(false);
                }
            };

            actionBtn.addEventListener('click', onConfirm);
            modalEl.addEventListener('hidden.bs.modal', onHidden);
            modal.show();
        });
    }

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function formatDate(dateStr) {
        if (!dateStr) return '-';
        const d = new Date(dateStr + (dateStr.length === 10 ? 'T00:00:00' : ''));
        return Number.isNaN(d.getTime()) ? dateStr : d.toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' });
    }

    function formatDateTime(dtStr) {
        if (!dtStr) return '-';
        const d = new Date(dtStr);
        return Number.isNaN(d.getTime()) ? dtStr : d.toLocaleString(undefined, { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
    }

    TF.api = {
        get: (url, opts) => request(url, { ...opts, method: 'GET' }),
        post: (url, body, opts) => request(url, { ...opts, method: 'POST', body: body instanceof FormData ? body : JSON.stringify(body) }),
        put: (url, body, opts) => request(url, { ...opts, method: 'PUT', body: JSON.stringify(body) }),
        patch: (url, body, opts) => request(url, { ...opts, method: 'PATCH', body: body ? JSON.stringify(body) : undefined }),
        del: (url, opts) => request(url, { ...opts, method: 'DELETE' }),
        raw: (url, opts) => request(url, { ...opts, rawResponse: true })
    };
    TF.toast = showToast;
    TF.emptyState = emptyState;
    TF.confirm = confirmAction;
    TF.esc = escapeHtml;
    TF.formatDate = formatDate;
    TF.formatDateTime = formatDateTime;
})(window.TaskFlow);
