const VOICE = {
    Recognition: window.SpeechRecognition || window.webkitSpeechRecognition,

    get supported() {
        return !!this.Recognition;
    },

    // True when the user ticked "Voice input" in their settings
    enabled() {
        const prefs = A11Y.loadStored();
        return !!(prefs && prefs.voiceInputEnabled);
    },

    // Add or remove the mic button under each listed field to match the current settings
    refresh(fieldIds) {
        fieldIds.forEach((id) => {
            const field = document.getElementById(id);
            if (!field) return;
            const existing = document.getElementById('mic-' + id);
            const wanted = this.supported && this.enabled();
            if (wanted && !existing) this.attach(field);
            if (!wanted && existing) existing.remove();
        });
    },

    attach(field) {
        const button = document.createElement('button');
        button.type = 'button';
        button.id = 'mic-' + field.id;
        button.className = 'btn btn-outline-secondary btn-sm mt-1 mb-2';
        button.textContent = 'Speak';
        button.setAttribute('aria-pressed', 'false');
        button.setAttribute('aria-label', 'Speak to fill in this field');

        let recognition = null;
        const reset = () => {
            button.textContent = 'Speak';
            button.setAttribute('aria-pressed', 'false');
            recognition = null;
        };

        button.addEventListener('click', () => {
            if (recognition) {            // already listening: stop
                recognition.stop();
                return;
            }
            recognition = new this.Recognition();
            recognition.lang = 'en-IN';
            recognition.interimResults = false;
            recognition.continuous = false;

            recognition.onresult = (event) => {
                const text = event.results[0][0].transcript;
                field.value = (field.value ? field.value + ' ' : '') + text;
            };
            recognition.onerror = (event) => {
                const reasons = {
                    'not-allowed': 'Microphone permission was denied. Allow it in the address bar.',
                    'no-speech': 'No speech was heard. Please try again.',
                    'network': 'Voice input needs an internet connection.'
                };
                const text = reasons[event.error] || 'Voice input failed: ' + event.error;
                if (typeof showMessage === 'function') showMessage(text, 'warning');
            };
            recognition.onend = reset;

            recognition.start();
            button.textContent = 'Listening... tap to stop';
            button.setAttribute('aria-pressed', 'true');
        });

        field.insertAdjacentElement('afterend', button);
    }
};