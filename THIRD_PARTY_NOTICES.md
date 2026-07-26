# Third-Party Notices

The MIT license in this repository applies only to original project code and documentation authored for this tool. It does not relicense third-party software, game assets, fonts, screenshots, trademarks, or data.

| Component | Upstream license / status | Use in this project |
| --- | --- | --- |
| React / React DOM | MIT | User interface runtime |
| Vite | MIT | Build and development tooling |
| Lucide | ISC | Interface icons |
| Capacitor | MIT | Android application shell |
| Capacitor Filesystem | MIT | Android v4/v5 private accessory-library persistence |
| Gradle build tooling | Apache-2.0 | Android and Fabric builds; the Fabric Gradle 9.5.0 Wrapper JAR is committed for reproducible builds |
| Fabric Loader | Apache-2.0 | Client-side mod loader API |
| Fabric API | Apache-2.0 | Key binding, client lifecycle, command and screen events |
| Fabric Loom | Apache-2.0 | Development-time Minecraft/Fabric build plugin |
| Yarn mappings | CC0-1.0 | Development-time Minecraft 1.21.8 symbol mappings |
| Gson | Apache-2.0 | Fabric accessory-library JSON serialization; provided by the Minecraft runtime |
| JUnit 5 | EPL-2.0 | Fabric domain, parser and storage tests only |
| Tesseract.js | Apache-2.0 | Browser OCR worker |
| Tesseract OCR core | Apache-2.0 | WebAssembly OCR engine |
| Tesseract language data | Apache-2.0 or upstream model-specific terms | Simplified Chinese and English recognition in release packages |
| Node.js | MIT plus bundled third-party notices | Portable local HTTP runtime in Windows release packages |
| GNU Unifont | GPL-2.0-or-later with font embedding exception | Development-time glyph reference used by the Minecraft font template generator |
| Source Han Sans | SIL Open Font License 1.1 | Optional local ModernUI calibration only; font files are not committed or shipped |
| Inter | SIL Open Font License 1.1 | Optional local ModernUI calibration only; font files are not committed or shipped |

`src/generated/minecraftFontV4.ts` contains compatibility glyph data generated from Minecraft 1.21.8 client font resources and GNU Unifont references. That data is not granted under this repository's MIT license. Minecraft names, visual assets, and trademarks belong to their respective owners.

ModernUI and Minecraft client JARs, local font files, real tooltip screenshots and player data are deliberately excluded from this repository. The only newly committed executable JAR for the Fabric source project is the standard Gradle Wrapper bootstrap; Minecraft and Fabric dependencies are downloaded from their upstream repositories during source builds and are not embedded in the mod JAR.

For complete upstream license texts, consult each dependency's package or official repository. Release ZIPs are distributed for user convenience and retain all applicable upstream license obligations.
