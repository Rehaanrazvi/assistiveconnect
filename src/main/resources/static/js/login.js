const messageBox = document.getElementById('message');

let pendingEmail = null;
const resendBox = document.getElementById('resend-box');
const resendBtn = document.getElementById('resend-btn');

function offerResend(email) {
    pendingEmail = email;
    resendBox.classList.remove('d-none');
}

resendBtn.addEventListener('click', async () => {
    resendBtn.disabled = true;
    try {
        const data = await API.request('/api/auth/resend-verification', {
            method: 'POST',
            body: { email: pendingEmail }
        });
        showMessage(data.message, 'success');
    } catch (error) {
        showMessage(error.message, 'danger');
    } finally {
        resendBtn.disabled = false;
    }
});

function showMessage(text, type) {
    // type is a Bootstrap colour: 'danger' (red), 'success' (green)
    messageBox.innerHTML = '';
    const alert = document.createElement('div');
    alert.className = 'alert alert-' + type;
    alert.textContent = text;
    messageBox.appendChild(alert);
}

function setBusy(form, busy) {
    const button = form.querySelector('button[type="submit"]');
    button.disabled = busy;
}

// Called after a successful login or registration
function onSignedIn(data) {
    API.saveSession(data);
    if (data.role === 'ADMIN') {
        window.location.href = 'admin.html';
    } else if (data.role === 'CAREGIVER') {
        window.location.href = 'caregiver.html';
    } else {
        window.location.href = 'dashboard.html';
    }
}
// ---- Sign in ----
document.getElementById('login-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.target;
    const email = document.getElementById('login-email').value.trim();
    setBusy(form, true);
    try {
        const data = await API.request('/api/auth/login', {
            method: 'POST',
            body: { email: email, password: document.getElementById('login-password').value }
        });
        onSignedIn(data);
    } catch (error) {
        const notVerified = error.code === 'EMAIL_NOT_VERIFIED';
        showMessage(error.message, notVerified ? 'warning' : 'danger');
        if (notVerified) offerResend(email);
    } finally {
        setBusy(form, false);
    }
});

//------register-------
document.getElementById('register-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.target;
    const email = document.getElementById('reg-email').value.trim();
    setBusy(form, true);
    try {
        await API.request('/api/auth/register', {
            method: 'POST',
            body: {
                name: document.getElementById('reg-name').value.trim(),
                email: email,
                phone: document.getElementById('reg-phone').value.trim(),
                password: document.getElementById('reg-password').value,
                accountType: document.querySelector('input[name="reg-type"]:checked').value
            }
        });
        form.reset();
        showMessage('Account created. We sent a link to ' + email
            + '. Open it to verify your email, then sign in. Check your spam folder too.', 'success');
        offerResend(email);
        document.getElementById('login-email').value = email;
        bootstrap.Tab.getOrCreateInstance(document.getElementById('login-tab')).show();
    } catch (error) {
        showMessage(error.message, 'danger');
    } finally {
        setBusy(form, false);
    }
});
// Quick accessibility controls before signing in
const sizeBtn = document.getElementById('text-size-btn');
const contrastBtn = document.getElementById('contrast-btn');
const SIZES = ['MEDIUM', 'LARGE', 'EXTRA_LARGE'];
const SIZE_LABELS = { MEDIUM: 'Medium', LARGE: 'Large', EXTRA_LARGE: 'Extra large' };

function currentPrefs() {
    return A11Y.loadStored() || { preferredTextSize: 'MEDIUM', highContrastEnabled: false };
}

function refreshLoginControls() {
    const p = currentPrefs();
    sizeBtn.textContent = 'Text size: ' + SIZE_LABELS[p.preferredTextSize || 'MEDIUM'];
    contrastBtn.setAttribute('aria-pressed', p.highContrastEnabled ? 'true' : 'false');
}

sizeBtn.addEventListener('click', () => {
    const p = currentPrefs();
    const next = SIZES[(SIZES.indexOf(p.preferredTextSize || 'MEDIUM') + 1) % SIZES.length];
    A11Y.store({ ...p, preferredTextSize: next });
    refreshLoginControls();
});

contrastBtn.addEventListener('click', () => {
    const p = currentPrefs();
    A11Y.store({ ...p, highContrastEnabled: !p.highContrastEnabled });
    refreshLoginControls();
});

refreshLoginControls();