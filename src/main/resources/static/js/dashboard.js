// Guard: if nobody is logged in, go back to the login page
const user = API.getUser();
if (!API.getToken() || !user) {
    window.location.href = 'index.html';
} else if (user.role === 'ADMIN') {
    window.location.href = 'admin.html';
} else if (user.role === 'CAREGIVER') {
    window.location.href = 'caregiver.html';
}

let contactsCache = [];
let requestsCache = [];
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
    SPEECH.speakIfEnabled(text);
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
        const warning = document.getElementById('no-contacts-warning');
        if (event.alertedCount === 0) {
            // Nobody was told, so do not say "sent". Point to the emergency number instead.
            warning.classList.remove('d-none');
            showMessage('Nobody was alerted. You have no emergency contacts saved. Call 112 now.', 'danger');
        } else {
            warning.classList.add('d-none');
            const who = (typeof event.alertedCount === 'number')
                ? ' to ' + event.alertedCount + (event.alertedCount === 1 ? ' contact' : ' contacts')
                : '';
            showMessage('SOS sent' + who + ' ' + where + '. Event #' + event.id + '.', 'success');
        }
        loadSosHistory();
        loadNotifications();
        setTimeout(loadNotifications, 4000);   // refresh once more so SENT/FAILED shows after the background send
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
        contactsCache = contacts;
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
        requestsCache = requests;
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

    // Who is helping (or that nobody has taken it yet)
    const helper = document.createElement('div');
    helper.className = 'small text-muted mt-1';
    if (r.caregiverName) {
        helper.textContent = 'Accepted by ' + r.caregiverName;
    } else if (r.status === 'PENDING') {
        helper.textContent = 'Waiting for a caregiver to accept';
    }
    if (helper.textContent) {
        li.appendChild(helper);
    }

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

const sosList = document.getElementById('sos-list');
const notificationList = document.getElementById('notification-list');

// Instants arrive as ISO text; show them in the user's local time
function formatTime(iso) {
    return iso ? new Date(iso).toLocaleString('en-IN') : '';
}

function emptyItem(text) {
    const li = document.createElement('li');
    li.className = 'list-group-item text-muted';
    li.textContent = text;
    return li;
}

async function loadSosHistory() {
    try {
        const events = await API.request('/api/emergency/events');
        sosList.innerHTML = '';
        if (events.length === 0) {
            sosList.appendChild(emptyItem('No SOS alerts yet.'));
            return;
        }
        events.forEach((e) => sosList.appendChild(buildSosItem(e)));
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

function buildSosItem(e) {
    const li = document.createElement('li');
    li.className = 'list-group-item';

    const top = document.createElement('div');
    top.className = 'd-flex justify-content-between align-items-center';
    const title = document.createElement('strong');
    title.textContent = 'SOS #' + e.id;
    const badge = document.createElement('span');
    badge.className = 'badge text-bg-' + (e.status === 'ACTIVE' ? 'danger' : 'success');
    badge.textContent = e.status;
    top.appendChild(title);
    top.appendChild(badge);
    li.appendChild(top);

    const when = document.createElement('div');
    when.className = 'small text-muted';
    when.textContent = formatTime(e.triggeredAt);
    li.appendChild(when);

    if (e.latitude != null && e.longitude != null) {
        const link = document.createElement('a');
        link.href = 'https://www.google.com/maps?q=' + e.latitude + ',' + e.longitude;
        link.target = '_blank';
        link.rel = 'noopener';
        link.className = 'small';
        link.textContent = 'View location on map';
        li.appendChild(link);
    }

    if (e.status === 'ACTIVE') {
        const resolve = document.createElement('button');
        resolve.type = 'button';
        resolve.className = 'btn btn-outline-success btn-sm d-block mt-2';
        resolve.textContent = 'Mark resolved';
        resolve.addEventListener('click', async () => {
            try {
                await API.request('/api/emergency/events/' + e.id + '/resolve', { method: 'PATCH' });
                loadSosHistory();
            } catch (error) {
                showMessage(error.message, 'danger');
            }
        });
        li.appendChild(resolve);
    }
    return li;
}

async function loadNotifications() {
    try {
        const items = await API.request('/api/notifications');
        notificationList.innerHTML = '';
        if (items.length === 0) {
            notificationList.appendChild(emptyItem('No notifications yet.'));
            return;
        }
        items.forEach((n) => {
            const li = document.createElement('li');
            li.className = 'list-group-item';
            const head = document.createElement('div');
            head.className = 'small text-muted';
            head.textContent = formatTime(n.createdAt) + ' · to ' + n.recipient
                + (n.status ? ' · ' + n.status : '');
            const body = document.createElement('div');
            body.textContent = n.message;
            li.appendChild(head);
            li.appendChild(body);
            notificationList.appendChild(li);
        });
    } catch (error) {
        showMessage(error.message, 'danger');
    }
}

loadSosHistory();
loadNotifications();

const readBtn = document.getElementById('read-btn');

function buildSummary() {
    const parts = ['Hello ' + user.name + '.'];

    if (contactsCache.length === 0) {
        parts.push('You have no emergency contacts saved.');
    } else {
        const names = contactsCache.map((c) => c.name).join(', ');
        parts.push('You have ' + contactsCache.length + ' emergency contacts: ' + names + '.');
    }

    const active = requestsCache.filter((r) => r.status === 'PENDING' || r.status === 'ASSIGNED' || r.status === 'IN_PROGRESS');
    if (active.length === 0) {
        parts.push('You have no open assistance requests.');
    } else {
        parts.push('You have ' + active.length + ' open assistance requests.');
        active.forEach((r) => {
            parts.push(r.category + ' request is ' + r.status.replace('_', ' ').toLowerCase() + '.');
        });
    }
    return parts.join(' ');
}

if (!SPEECH.supported) {
    readBtn.disabled = true;
    readBtn.textContent = 'Read aloud not supported in this browser';
}

readBtn.addEventListener('click', () => {
    if (SPEECH.isSpeaking()) {
        SPEECH.stop();
        readBtn.textContent = 'Read my summary aloud';
        return;
    }
    SPEECH.speak(buildSummary());
    readBtn.textContent = 'Stop reading';
    // Reset the label when speech finishes
    const timer = setInterval(() => {
        if (!SPEECH.isSpeaking()) {
            readBtn.textContent = 'Read my summary aloud';
            clearInterval(timer);
        }
    }, 500);
});
// Mic buttons for these text fields, shown only when Voice input is enabled in settings
const VOICE_FIELDS = ['r-description', 'p-notes'];
document.addEventListener('prefs-changed', () => VOICE.refresh(VOICE_FIELDS));
VOICE.refresh(VOICE_FIELDS);