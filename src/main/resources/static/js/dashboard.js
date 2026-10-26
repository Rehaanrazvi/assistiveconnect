// Guard: if nobody is logged in, go back to the login page
const user = API.getUser();
if (!API.getToken() || !user) {
    window.location.href = 'index.html';
}

document.getElementById('welcome').textContent = 'Welcome, ' + user.name;
document.getElementById('role-line').textContent = 'Signed in as ' + user.role;

document.getElementById('logout-btn').addEventListener('click', () => {
    A11Y.clear();
    API.clearSession();
    window.location.href = 'index.html';
});
const messageBox = document.getElementById('message');
const sosBtn = document.getElementById('sos-btn');

function showMessage(text, type) {
    messageBox.innerHTML = '';
    const alert = document.createElement('div');
    alert.className = 'alert alert-' + type;
    alert.textContent = text;
    messageBox.appendChild(alert);
}

// Ask the browser for the current position. Resolves to null if unavailable or denied.
function getLocation() {
    return new Promise((resolve) => {
        if (!navigator.geolocation) {
            resolve(null);
            return;
        }
        navigator.geolocation.getCurrentPosition(
            (pos) => resolve({ latitude: pos.coords.latitude, longitude: pos.coords.longitude }),
            () => resolve(null),
            { enableHighAccuracy: true, timeout: 8000 }
        );
    });
}

sosBtn.addEventListener('click', async () => {
    // Guard against accidental taps
    if (!confirm('Send an emergency SOS to your contacts?')) {
        return;
    }
    sosBtn.disabled = true;
    showMessage('Getting your location and sending SOS...', 'warning');
    try {
        const location = await getLocation();
        const body = location ? location : {};   // SOS still works without location
        const event = await API.request('/api/emergency/sos', { method: 'POST', body: body });
        const where = location ? 'with your location' : 'without location (permission denied)';
        showMessage('SOS sent ' + where + '. Event #' + event.id + '.', 'success');
    } catch (error) {
        showMessage(error.message, 'danger');
    } finally {
        sosBtn.disabled = false;
    }
});
const contactList = document.getElementById('contact-list');
const contactForm = document.getElementById('contact-form');

async function loadContacts() {
    try {
        const contacts = await API.request('/api/contacts');
        contactList.innerHTML = '';
        if (contacts.length === 0) {
            const empty = document.createElement('li');
            empty.className = 'list-group-item text-muted';
            empty.textContent = 'No contacts yet. Add one below.';
            contactList.appendChild(empty);
            return;
        }
        contacts.forEach((c) => contactList.appendChild(buildContactItem(c)));
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

function buildContactItem(c) {
    const li = document.createElement('li');
    li.className = 'list-group-item d-flex justify-content-between align-items-center';

    const info = document.createElement('div');
    // textContent (not innerHTML) so user-typed text can never run as HTML
    const name = document.createElement('strong');
    name.textContent = c.name + (c.primaryContact ? ' (primary)' : '');
    const details = document.createElement('div');
    details.className = 'small text-muted';
    details.textContent = c.phone + (c.relationship ? ' · ' + c.relationship : '');
    info.appendChild(name);
    info.appendChild(details);

    const del = document.createElement('button');
    del.type = 'button';
    del.className = 'btn btn-outline-danger btn-sm';
    del.textContent = 'Delete';
    del.setAttribute('aria-label', 'Delete contact ' + c.name);
    del.addEventListener('click', async () => {
        if (!confirm('Delete ' + c.name + '?')) return;
        try {
            await API.request('/api/contacts/' + c.id, { method: 'DELETE' });
            loadContacts();
        } catch (error) {
            showMessage(error.message, 'danger');
        }
    });

    li.appendChild(info);
    li.appendChild(del);
    return li;
}

contactForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    try {
        await API.request('/api/contacts', {
            method: 'POST',
            body: {
                name: document.getElementById('c-name').value.trim(),
                phone: document.getElementById('c-phone').value.trim(),
                relationship: document.getElementById('c-relationship').value.trim(),
                email: document.getElementById('c-email').value.trim(),
                primaryContact: document.getElementById('c-primary').checked
            }
        });
        contactForm.reset();
        showMessage('Contact added.', 'success');
        loadContacts();
    } catch (error) {
        showMessage(error.message, 'danger');
    }
});

loadContacts();   // run once when the page opens

const requestList = document.getElementById('request-list');
const requestForm = document.getElementById('request-form');

// Bootstrap badge colour for each status
const STATUS_COLOURS = {
    PENDING: 'warning',
    ASSIGNED: 'info',
    IN_PROGRESS: 'primary',
    COMPLETED: 'success',
    CANCELLED: 'secondary'
};

async function loadRequests() {
    try {
        const requests = await API.request('/api/requests');
        requestList.innerHTML = '';
        if (requests.length === 0) {
            const empty = document.createElement('li');
            empty.className = 'list-group-item text-muted';
            empty.textContent = 'No requests yet.';
            requestList.appendChild(empty);
            return;
        }
        requests.forEach((r) => requestList.appendChild(buildRequestItem(r)));
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

function buildRequestItem(r) {
    const li = document.createElement('li');
    li.className = 'list-group-item';

    const top = document.createElement('div');
    top.className = 'd-flex justify-content-between align-items-center';

    const title = document.createElement('strong');
    title.textContent = r.category;

    const badge = document.createElement('span');
    badge.className = 'badge text-bg-' + (STATUS_COLOURS[r.status] || 'secondary');
    badge.textContent = r.status.replace('_', ' ');

    top.appendChild(title);
    top.appendChild(badge);

    const desc = document.createElement('div');
    desc.className = 'small mt-1';
    desc.textContent = r.description;

    li.appendChild(top);
    li.appendChild(desc);

    if (r.status === 'PENDING' || r.status === 'ASSIGNED') {
        const cancel = document.createElement('button');
        cancel.type = 'button';
        cancel.className = 'btn btn-outline-danger btn-sm mt-2';
        cancel.textContent = 'Cancel request';
        cancel.addEventListener('click', async () => {
            if (!confirm('Cancel this request?')) return;
            try {
                await API.request('/api/requests/' + r.id + '/cancel', { method: 'PATCH' });
                loadRequests();
            } catch (error) {
                showMessage(error.message, 'danger');
            }
        });
        li.appendChild(cancel);
    }
    return li;
}

requestForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    try {
        await API.request('/api/requests', {
            method: 'POST',
            body: {
                category: document.getElementById('r-category').value,
                description: document.getElementById('r-description').value.trim()
            }
        });
        requestForm.reset();
        showMessage('Request sent. A caregiver will pick it up.', 'success');
        loadRequests();
    } catch (error) {
        showMessage(error.message, 'danger');
    }
});

loadRequests();
const profileForm = document.getElementById('profile-form');

async function loadProfile() {
    try {
        const p = await API.request('/api/users/profile');
        document.getElementById('p-disability').value = p.disabilityType || '';
        document.getElementById('p-text-size').value = p.preferredTextSize || 'MEDIUM';
        document.getElementById('p-contrast').checked = p.highContrastEnabled;
        document.getElementById('p-screen-reader').checked = p.screenReaderEnabled;
        document.getElementById('p-voice').checked = p.voiceInputEnabled;
        document.getElementById('p-notes').value = p.additionalNotes || '';
        A11Y.store(p);
    } catch (error) {
        // No profile saved yet: leave the form with its defaults
    }
}

profileForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    try {
        const saved = await API.request('/api/users/profile', {
            method: 'PUT',
            body: {
                disabilityType: document.getElementById('p-disability').value,
                preferredTextSize: document.getElementById('p-text-size').value,
                highContrastEnabled: document.getElementById('p-contrast').checked,
                screenReaderEnabled: document.getElementById('p-screen-reader').checked,
                voiceInputEnabled: document.getElementById('p-voice').checked,
                additionalNotes: document.getElementById('p-notes').value.trim()
            }
        });
        A11Y.store(saved);
        showMessage('Settings saved.', 'success');

    } catch (error) {
        showMessage(error.message, 'danger');
    }
});

loadProfile();