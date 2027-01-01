# PixelForge AI — Functionality-First Roadmap

Target branch: `release/v0.2.0`

## Goal

Deliver one reliable Android creative workspace combining Photo Lab and Create Studio. Stabilize existing interactions and project integrity before expanding the feature set.

## Changes applied in this pass

- Create Studio now records an undo snapshot at the beginning of a layer drag. Moving a text, image, or shape can therefore be undone as one operation instead of leaving the move outside the undo history.
- Create Studio now restores and saves the selected canvas preset and gradient mode.
- Draft persistence now observes gradient start/end colour changes and saves them immediately, rather than waiting for an unrelated layer/background update.

## Phase 1 — Editing reliability (next)

1. **Gesture and selection**
   - Verify tap-to-select, drag-to-move, resize, rotate, multi-touch, and deselect behaviour for text, images, and shapes.
   - Ensure selected-layer handles do not block normal canvas gestures.
   - Coalesce slider changes into one undo step per completed adjustment, not one step per slider frame.
2. **Project persistence**
   - Persist the full project document: canvas preset, background/gradient, layer order, visibility, transforms, text/image/shape properties, and durable image references.
   - Add explicit Save, Open, Duplicate, Rename, and Delete project actions.
   - Handle unavailable image/font references gracefully and show a recovery message.
3. **Photo Lab**
   - Replace the current Export placeholder with an actual export action.
   - Export the rendered edit, not the original source bitmap; verify crop, transforms, masks, HSL, tone curve, and local adjustments are included.
   - Keep original image data untouched and provide clear export progress/errors.
4. **Navigation**
   - Replace Projects and AI Studio placeholders only when their workflows are implemented.
   - Preserve the active project/editor state when navigating between Photo Lab and Create Studio.

## Phase 2 — Photo Lab correctness

- Verify every slider changes the preview and has a predictable reset value.
- Verify before/after always shows the unmodified source.
- Verify crop ratio, rotation, flip, brush mask, AI subject/background masks, and mask inversion.
- Verify shader uniforms are reapplied after GL surface recreation and app pause/resume.
- Add a tested high-resolution export path with bounded memory use.

## Phase 3 — Create Studio correctness

- Verify text/image/shape position, size, rotation, opacity, ordering, visibility, and deletion.
- Verify font selection and imported-font persistence.
- Verify text effects, curved text, letter spacing, and word spacing.
- Ensure canvas preview and exported output use the same layer renderer and coordinate system.
- Add project thumbnails and recent-project recovery.

## Phase 4 — Validation and release gate

- Build debug APK on GitHub Actions.
- Run unit tests for project serialization, transform bounds, colour/gradient persistence, and export naming.
- Run device checks across supported Android API levels for picker permissions, GL lifecycle, large images, and MediaStore export.
- Do not publish a release until the APK build and the critical manual acceptance checks pass.

## Acceptance checklist

- [ ] Add text, image, and shape; select and move each; undo and redo each operation.
- [ ] Change text/font/image/shape properties; switch tabs; confirm values remain.
- [ ] Change gradient colours and canvas preset; close and reopen Create Studio; confirm restoration.
- [ ] Force-stop and relaunch the app; confirm the saved draft and its image references still work.
- [ ] Edit a photo; use before/after; export; compare exported pixels and crop to the preview.
- [ ] Rotate the device or background/resume the app; confirm the GL preview is restored.
- [ ] Export PNG and JPEG; confirm files appear in Pictures/PixelForge and can be opened.

## Known gaps observed in the current branch

- Photo Lab's Export button currently only updates a status message; it does not export.
- Home's Projects and AI Studio destinations are placeholders.
- Create Studio's slider update helper currently records history on each changed slider value; slider gesture coalescing remains a Phase 1 task.
- Full-resolution export of live Photo Lab shader adjustments still requires verification.
