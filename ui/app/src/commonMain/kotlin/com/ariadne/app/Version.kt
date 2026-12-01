package com.ariadne.app

/**
 * What this copy of the app calls itself.
 *
 * Kept here rather than read from the Android build because the same number has to be
 * printed on the More page of every target — desktop, iOS and the stills — and a
 * version that only exists in one platform's manifest is a version nobody can quote in
 * a bug report. `version.properties` at the repository root remains the release
 * authority; this constant is the string it ships, and the two are checked together by
 * `tools/release-version-check.sh`.
 */
public object AppVersion {
    public const val code: Int = 2
    public const val name: String = "1.1.0"
}
