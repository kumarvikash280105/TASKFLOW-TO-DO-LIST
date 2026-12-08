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

    function showToast(message, variant = 'success') {
        const container = document.getElementById('toastContainer');
        if (!container) return;

        const bgClass = {
            success: 'text-bg-success',
            danger: 'text-bg-danger',
            warning: 'text-bg-warning',
            info: 'text-bg-primary'
        }[variant] || 'text-bg-primary';

        const el = document.createElement('div');
        el.className = `toast align-items-center ${bgClass} border-0`;
        el.setAttribute('role', 'alert');
        el.innerHTML = `
            <div class="d-flex">
                <div class="toast-body">${escapeHtml(message)}</div>
                <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast"></button>
            </div>
        `;
        container.appendChild(el);
        if (window.bootstrap && window.bootstrap.Toast) {
            const toast = new window.bootstrap.Toast(el, { delay: 3500 });
            toast.show();
            el.addEventListener('hidden.bs.toast', () => el.remove());
        } else {
            el.classList.add('show');
            setTimeout(() => el.remove(), 3500);
        }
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
    TF.confirm = confirmAction;
    TF.esc = escapeHtml;
    TF.formatDate = formatDate;
    TF.formatDateTime = formatDateTime;
})(window.TaskFlow);
