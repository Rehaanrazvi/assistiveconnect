const A11Y = {
    KEY: 'ac_prefs',

    // Save preferences in the browser so every page can apply them instantly
        store(profile) {
            try {
                localStorage.setItem(this.KEY, JSON.stringify({
                    preferredTextSize: profile.preferredTextSize,
                    highContrastEnabled: profile.highContrastEnabled,
                    screenReaderEnabled: profile.screenReaderEnabled,
                    voiceInputEnabled: profile.voiceInputEnabled
                }));
            } catch (e) { /* storage blocked: ignore */ }
            this.apply(profile);
            document.dispatchEvent(new Event('prefs-changed'));
        },

    // Turn the preferences into CSS classes on <html>
    apply(prefs) {
        const html = document.documentElement;
        html.classList.remove('text-large', 'text-xlarge', 'high-contrast');
        if (!prefs) return;
        if (prefs.preferredTextSize === 'LARGE') html.classList.add('text-large');
        if (prefs.preferredTextSize === 'EXTRA_LARGE') html.classList.add('text-xlarge');
        if (prefs.highContrastEnabled) html.classList.add('high-contrast');
    },

    loadStored() {
        try {
            return JSON.parse(localStorage.getItem(this.KEY));
        } catch (e) {
            return null;
        }
    },

    clear() {
        try { localStorage.removeItem(this.KEY); } catch (e) { /* ignore */ }
        this.apply(null);
    }
};

// Apply stored preferences as soon as the script loads
A11Y.apply(A11Y.loadStored());