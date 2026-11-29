# More and camera reference refresh

Historical reference pass. The later [design audit](DESIGN-AUDIT.md) supersedes
its italic type, decorative bars, card treatment and artwork.

Presentation-only update to the shared Compose More page and capture overlay.

- More: travel-paper backdrop, italic serif heading, existing preferences shortcut,
  photo-backed real journey card, rounded quick-access cards, grouped device tools,
  inline legal links. Feedback and the privacy-boundary explanation remain below.
- Camera: pale travel artwork, journey-name capsule, white crop marks on the **real**
  platform viewfinder, library/waiting pills around the existing shutter, a receipt
  import card wired to the **same** library picker, and outlined manual entry.
- No fake journey dropdown, Recent gallery, memories feature, camera settings, or
  extra dock is introduced to mimic the reference. The overlay still closes back
  to the underlying page; the shared dock is unchanged.
- Day selection, waiting-day navigation, Meta glasses, permission handling, capture,
  picker availability, import errors and manual-entry callbacks are unchanged.
  The reference's decorative photos are not receipt images or destination claims.
- Compact/large-type More shortcuts stack; cards grow with text. Portrait capture
  uses a bounded viewfinder and scrollable content. Landscape retains the two-column
  arrangement with independently scrollable controls. Artwork is subdued at night.

## Verification

Local source gates: Kotlin syntax (not type checking), accessibility labels, source
conflicts and diff whitespace. The existing adversarial suite passes 187 tests plus
10 Python checks. No model, persistence, permission or platform-camera code changed.

The preview matrix already includes More phone/small/200%/desktop/night/feedback and
capture phone/desktop/200%. This update adds capture small, landscape, night and
scrolled 200% controls. These are **fixtures**, not proof of a successful render.
Full Compose compilation and the real browser screenshot matrix are checked by CI;
inspect the latest commit's results rather than reusing prior-build evidence.
Device camera/OCR behavior is not reverified by this visual update.
