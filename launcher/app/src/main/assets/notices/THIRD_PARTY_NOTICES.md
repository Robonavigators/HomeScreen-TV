# Third-party notices

- CleanYourTV, copyright 2026 Gathin, MIT; imported `launcher/` from pinned upstream commit `2e51b2920d3c1162cdc1cbbcb760ff745a34e29a`. The original upstream license is in `licenses/CleanYourTV-MIT.txt`.
- Outfit typeface: SIL Open Font License 1.1, `licenses/FONT-LICENSE-OFL.txt`.
- Microsoft Fluent Emoji Halloween art: MIT, `licenses/ICONS-LICENSE-FLUENT-EMOJI.txt`.
- AndroidX RecyclerView/DynamicAnimation: upstream dependency coordinates and notices; AndroidX test tooling is test-only. Review resolved transitive license notices before release.
- `docs/upstream/module-card-spec.md` is the MIT upstream module-card contract; its historical names identify upstream interoperability, not affiliation.

Modifications: distinct fixed application identity; original icon/banner and app label; internal TV Control activity and menu/settings entry points; native read-only diagnostic modules; Android test and CI workflow. Upstream device-specific install scripts are deliberately not shipped in this candidate because they require independent review and package-ID adaptations. No Tellyscope GPL code or media imported.
