// Shared helper for talking to the backend. Every page uses this file.

const API = {

    // ---- Session: where we keep the logged-in user's token ----
    saveSession(data) {
        localStorage.setItem('token', data.token);
        localStorage.setItem('user', JSON.stringify({
            name: data.name,
            email: data.email,
            role: data.role
        }));
    },

    getToken() {
        return localStorage.getItem('token');
    },

    getUser() {
        try {
            return JSON.parse(localStorage.getItem('user'));
        } catch (e) {
            return null;
        }
    },

    clearSession() {
        localStorage.removeItem('token');
        localStorage.removeItem('user');
    },

    // ---- One function for every API call ----
    async request(path, { method = 'GET', body } = {}) {
        const headers = { 'Content-Type': 'application/json' };

        // Send the token on every call EXCEPT login/register
        const token = this.getToken();
        if (token && !path.startsWith('/api/auth/')) {
            headers['Authorization'] = 'Bearer ' + token;
        }

        const response = await fetch(path, {
            method: method,
            headers: headers,
            body: body ? JSON.stringify(body) : undefined
        });

        // 204 = success with no content (e.g. delete)
        if (response.status === 204) {
            return null;
        }

        // Try to read the JSON the server sent back
        let data = null;
        try {
            data = await response.json();
        } catch (e) {
            // response had no JSON body (for example a bare 403)
        }

        if (!response.ok) {
            // An expired or invalid session: clear it and go to the sign-in page
            if (response.status === 401 && !path.startsWith('/api/auth/')) {
                this.clearSession();
                window.location.href = 'index.html';
            }
            const error = new Error(API.errorMessage(response.status, data));
            error.status = response.status;
            error.code = data && data.code;     // for example EMAIL_NOT_VERIFIED
            throw error;
        }
        return data;
    },

    // Turn the server's error JSON into one readable sentence
    errorMessage(status, data) {
        if (data && data.errors) {
            return Object.values(data.errors).join('. ');   // validation errors
        }
        if (data && data.message) {
            return data.message;
        }
        if (status === 403) return 'You do not have permission to do that.';
        return 'Something went wrong (error ' + status + ').';
    }
};

// Register the service worker so the app can be installed
if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => {
        navigator.serviceWorker.register('/sw.js').catch((e) => console.log('SW failed', e));
    });
}