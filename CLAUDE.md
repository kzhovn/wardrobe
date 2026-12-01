# Wardrobe

Personal wardrobe tracker (replacing OpenWardrobe), phone app first. Requirements: `docs/requirements.md`;
build order: `docs/build-plan.md`; mockups: `docs/mockups/` (HTML, numbered); bundle format: `docs/bundle.md`.

- One Android module, Kotlin + Compose + Room, same toolchain versions as Raspberry (`~/self/personal_life/todo_app`).
- `model/` is plain Kotlin (no Android imports): the rules (types, slots, later layout, search) live there.
- Room entities double as the bundle's JSON: change a field and both move together; bump the Room version and
  add a migration once real data is on the phone.
- Background removal's model isn't in git: `tools/fetch_model.sh` once after cloning.
- Tests: `./gradlew :app:testDebugUnitTest` (Robolectric for Room). Install: `tools/install_phone.sh [--build]`
  (personal profile only).
- The OpenWardrobe export and converted bundles hold personal photos: keep them out of git (`*.wardrobe.zip`).
- Wording: "pants", never "trousers". Nothing is ever mandatory; incomplete is a hint.
