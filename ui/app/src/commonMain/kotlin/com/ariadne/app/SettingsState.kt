package com.ariadne.app

import com.ariadne.model.CurrencyCode
import com.ariadne.model.Settings
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException


internal class SettingsState {
    var settings = Settings()

/**
     * Choose the stock: light paper, night paper, or whatever the device asks for.
     *
     * The palette has existed in `:core:design` since the beginning and no target
     * ever selected it, so Preferences had to say "light paper only". This is the
     * switch it was missing. It is written to the store immediately: a paper
     * choice that resets when the app closes is a bug, not a preference.
     */
    internal fun AppModel.setThemeImpl(theme: Settings.Theme) {
        if (settings.theme == theme && _state.value.theme == theme) return
        settings = settings.copy(theme = theme)
        _state.value = _state.value.copy(theme = theme)
        scope.launch {
            runCatching { store.saveSettings(settings) }.onFailure(::report)
        }
    }

    internal fun AppModel.editProfileNameImpl(name: String) {
        val updated = settings.copy(displayName = name.take(40))
        settings = updated
        _state.value = _state.value.copy(displayName = updated.displayName)
        scope.launch {
            runCatching { store.saveSettings(updated) }.onFailure(::report)
        }
    }

    internal fun AppModel.confirmSetupImpl(language: String, currency: String, fromSettings: Boolean = false, completeOnboarding: Boolean = false) {
        if (_state.value.busy || SetupLanguage.of(language) == null || com.ariadne.model.CurrencyCatalog.of(currency) == null) return
        _state.value = _state.value.copy(busy = true, onboardingError = false)
        scope.launch {
            try {
                val chosenCurrency = CurrencyCode.of(currency)
                val updated = settings.copy(
                    appLanguage = language,
                    // The landing choice is the traveller's home currency. It is
                    // the default base for a first trip; existing trips retain
                    // their own base while sharing the home-currency target.
                    baseCurrency = if (_state.value.trips.isEmpty() && !fromSettings) chosenCurrency else settings.baseCurrency,
                    homeCurrency = chosenCurrency,
                    preferencesConfirmed = true,
                    introCompleted = settings.introCompleted || (completeOnboarding && !fromSettings),
                )
                persistHomeCurrency(chosenCurrency, updated)
                _state.value = _state.value.copy(
                    appLanguage = language,
                    preferencesConfirmed = true,
                    introCompleted = updated.introCompleted,
                    onboardingStep = if (fromSettings) _state.value.onboardingStep else 2,
                )
                if (completeOnboarding && !fromSettings) {
                    val returning = _state.value.onboardingReturnToSettings
                    _state.value = _state.value.copy(onboardingReturnToSettings = false)
                    if (returning) go(Route.Preferences) else startNewTrip()
                }
            } catch (cancel: CancellationException) { throw cancel
            } catch (error: Exception) {
                report(error)
                _state.value = _state.value.copy(onboardingError = true)
            } finally { _state.value = _state.value.copy(busy = false) }
        }
    }

    internal fun AppModel.onboardingPageImpl(step: Int) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(onboardingStep = step.coerceIn(0, 2), onboardingError = false)
    }

    internal fun AppModel.finishIntroImpl() {
        if (!_state.value.preferencesConfirmed || _state.value.busy) return
        _state.value = _state.value.copy(busy = true, onboardingError = false)
        scope.launch {
            try {
                val updated = settings.copy(introCompleted = true)
                store.saveSettings(updated)
                settings = updated
                val returnToSettings = _state.value.onboardingReturnToSettings
                _state.value = _state.value.copy(introCompleted = true, onboardingReturnToSettings = false)
                if (returnToSettings) go(Route.Preferences) else startNewTrip()
            } catch (cancel: CancellationException) { throw cancel
            } catch (error: Exception) {
                report(error)
                _state.value = _state.value.copy(onboardingError = true)
            } finally { _state.value = _state.value.copy(busy = false) }
        }
    }

    internal fun AppModel.replayIntroImpl() {
        _state.value = _state.value.copy(route = Route.Onboarding, onboardingReturnToSettings = true,
            onboardingStep = 0)
    }

}