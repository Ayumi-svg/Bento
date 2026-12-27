# Pumpkyy development workflow

- Start with STATUS.md and the relevant part of ROADMAP.md. Keep reads focused. Verify the current main branch and preserve local edits.
- Commit tested updates directly to main. Sync first, avoid force pushes and verify the remote commit after pushing. Commit the latest tested installable Bento JAR in build/libs with every update. Change the exact .gitignore exception when bumping versions and untrack the previous JAR. Keep other generated builds, game saves and secrets out of Git. Retain the Gradle wrapper and required compile dependencies.
- Use Java 21, Minecraft 1.21.1 and NeoForge 21.1.268. Run `./gradlew jar runGameTestServer` or the Windows wrapper. Test standalone and paired with the companion when touching integration. Use disposable worlds. Report skipped checks.
- Preserve mod IDs, saved data and optional integration. Keep gameplay server authoritative and client rendering separate. Preserve Pumpkyy and the GPL-3.0-only license; keep third-party materials under their own terms. Do not publish to CurseForge without explicit instructions.
- Keep the cozy wood and cream interface, readable spacing, centered icons, short labels, bouncy controls and unclipped text. Check long names and multiple GUI scales with `./gradlew runClient`.
- For versions, sync build.gradle, neoforge.mods.toml, LICENSE, README, STATUS and CHANGELOG. Deliver updates through GitHub main and build/libs. No separate chat downloads unless requested. Verify archives, metadata and assets. Keep messages concise.
