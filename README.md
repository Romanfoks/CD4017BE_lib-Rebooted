# CD4017BE_lib 8.4.0

Core library for Redstone Control 2 and other mods. Minecraft **1.21.1**, **NeoForge 21.1.267**, **Java 21**.

## Features
- **Microblock API** (4×4×4 sub-grid): `cd4017be.api.grid.*` — host blocks, grid parts, connection system
- **Scripted models (RCP)**: custom model format with scripting language for complex block/item models
- **TileEntity sync**: `@Sync` annotation, automatic field synchronization to client/world/GUI
- **Modular GUI system**: buttons, text fields, progress bars, dynamic formatted text, TooltipEditor
- **Network handlers**: packets, capabilities, fluid/item/energy handlers
- **Math utilities**: linear algebra (float[] vectors), complex numbers
- **Template implementations**: Block, Item, TileEntity, Container, GridPart, IItemHandler, IFluidHandler
- **Creative test blocks**: Lab Supply (item/fluid/energy), Microblock Structure, Block Bits, Microblock Workbench

## Sable Integration (8.4.0+)
- Cross-sub-level redstone signal propagation via reflection (`SableRedstoneCompat`)
- `Grid.redstoneSignal` queries `SubLevelContainer` → `SubLevel` → `EmbeddedPlotLevelAccessor`
- Runtime-only dependency: `ModList.get().isLoaded("sable")`, no hard dependency
- Requires Sable 2.0.7 (NeoForge) at runtime

## Sync Improvements
- `SyncTileEntity`: periodic full sync every 20 ticks (`syncCounter`)
- Restored distance checks in `onVisible`/`sendSync`

## Building
```bash
./gradlew build --no-daemon
```
Output: `build/libs/cd4017be_lib-1.21.1-8.4.0.jar` + sources jar

## Using as Dependency
```gradle
repositories {
    maven { url = "https://maven.pkg.github.com/Romanfoks/CD4017BE_lib-Rebooted" }
}
dependencies {
    compileOnly fg.deobf("com.cd4017be.lib:CD4017BE_lib:1.21.1-8.4.0")
}
```
Requires GitHub Packages credentials (read:packages scope).

## Versioning
`CD4017BE_lib-MinecraftVersion-MinecraftPort.ApiVersion.FeatureVersion.BuildNumber`
- MC version/port: breaking changes between MC versions
- ApiVersion: non-backwards-compatible API changes
- FeatureVersion: backwards-compatible additions
- BuildNumber: bug fixes

## Links
- Redstone Control 2: [RedstoneControl2-Rebooted](https://github.com/Romanfoks/RedstoneControl2-Rebooted)
- Sable: [dev.ryanhcode.sable](https://github.com/ryanhcode/Sable)