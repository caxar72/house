# House Upgrade (Fabric 1.21.11)

A fresh Fabric mod project. Craft `Блок дома` from 9 planks, place it on solid ground, then stand near the house and press **G** to open the upgrade menu.

## Upgrade costs
1. 32 planks
2. 48 cobblestone
3. 24 iron ingots
4. 32 glass
5. 32 gold ingots
6. 16 diamonds
7. 48 quartz
8. 24 emeralds
9. 32 amethyst shards
10. 8 netherite ingots

## Build
Run `gradle build` with Java 21. GitHub Actions workflow is included at `.github/workflows/build.yml`; download the `HouseUpgrade-JAR` artifact after a successful run.

## Notes
This is the first playable implementation: house placement, a G-key upgrade screen, server-side material checks, and ten upgrade tiers are included. The house generator is intentionally simple in this first pass and can be expanded with dedicated architectural templates, furniture, balconies, chimneys, and landscaping.
