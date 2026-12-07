const messageBox = document.getElementById('message');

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
    event.preventDefault();                       // stop the page from reloading
    const form = event.target;
    setBusy(form, true);
    try {
        const data = await API.request('/api/auth/login', {
            method: 'POST',
            body: {
                email: document.getElementById('login-email').value.trim(),
                password: document.getElementById('login-password').value
            }
        });
        onSignedIn(data);
    } catch (error) {
        showMessage(error.message, 'danger');
    } finally {
        setBusy(form, false);
    }
});

// ---- Register ----
document.getElementById('register-form').addEventListener('submit', async (event) => {
    event.preventDefault();
    const form = event.target;
    setBusy(form, true);
    try {
        const data = await API.request('/api/auth/register', {
            method: 'POST',
            body: {
                name: document.getElementById('reg-name').value.trim(),
                email: document.getElementById('reg-email').value.trim(),
                phone: document.getElementById('reg-phone').value.trim(),
                password: document.getElementById('reg-password').value
            }
        });
        onSignedIn(data);
    } catch (error) {
        showMessage(error.message, 'danger');
    } finally {
        setBusy(form, false);
    }
});