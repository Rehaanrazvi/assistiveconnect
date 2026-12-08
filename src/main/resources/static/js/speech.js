const SPEECH = {
    supported: 'speechSynthesis' in window,

    // True when the user ticked "I use a screen reader" in their settings
    enabled() {
        const prefs = A11Y.loadStored();
        return !!(prefs && prefs.screenReaderEnabled);
    },

    speak(text) {
        if (!this.supported || !text) return;
        window.speechSynthesis.cancel();              // stop anything already being read
        const utterance = new SpeechSynthesisUtterance(text);
        utterance.lang = 'en-IN';
        utterance.rate = 0.95;
        window.speechSynthesis.speak(utterance);
    },

    speakIfEnabled(text) {
        if (this.enabled()) this.speak(text);
    },

    isSpeaking() {
        return this.supported && window.speechSynthesis.speaking;
    },

    stop() {
        if (this.supported) window.speechSynthesis.cancel();
    }
};