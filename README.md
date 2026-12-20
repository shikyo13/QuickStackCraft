# QuickStack & Craft

<img align="right" src="docs/images/project-logo.png" width="128" height="128" alt="QuickStack &amp; Craft">

[![CurseForge](https://img.shields.io/curseforge/dt/1505147?logo=curseforge&label=CurseForge)](https://www.curseforge.com/minecraft/mc-mods/quickstack-craft)
[![Modrinth](https://img.shields.io/modrinth/dt/quickstack-craft?logo=modrinth&label=Modrinth)](https://modrinth.com/mod/quickstack-craft)
[![GitHub](https://img.shields.io/github/v/release/shikyo13/QuickStackCraft?logo=github)](https://github.com/shikyo13/QuickStackCraft/releases)
[![License](https://img.shields.io/badge/license-source--available-orange)](LICENSE)

QuickStack & Craft moves items between your inventory and nearby storage. You can search for materials, see which chest holds them, and fill a crafting grid without taking the ingredients out by hand.

[Watch the QuickStack & Craft showcase](https://youtu.be/vIWhbJHEjQw)

[Gallery and video guides](docs/gallery/README.md)

## Inventory controls

Put a diamond in a barrel and carry six more diamonds and an apple. Open your inventory and point at **Q**. The diamonds are marked because the barrel already contains diamonds. Click **Q** to send the six diamonds to the barrel. The apple stays with you.

| Button | What it does |
| --- | --- |
| **Q** · Quick Stack | Moves unlocked stacks from your main inventory into storage with matching items. |
| **R** · Restock | Tops up unlocked partial stacks in your inventory and hotbar. Empty slots stay empty. |
| **D** · Dump | Moves unlocked items from your main inventory into nearby storage with room, even if the item is new to that storage. |
| Magnifying glass | Searches nearby storage. |
| Gear | Opens QuickStack & Craft Settings. |

Quick Stack and Dump leave your hotbar alone. The markers on hover show potential matches by item type. The server checks the exact item, slot locks, access and free space before anything moves.

- **Move one stack.** Bind **Quick Stack Hovered Stack** in Controls. Point at a stack in your inventory or hotbar and press that key. Other stacks of the same item stay where they are.
- **Protect a slot.** Alt-click a player inventory slot to lock or unlock it. Locks persist through death. If you use ItemLocks, its locks also apply during transfers and crafting.
- **Place the controls.** In **Settings → Buttons**, select **Inventory** or **Open storage**. You can hide each set separately or adjust its position in pixels. Choose **Above inventory** for a single row that follows the recipe book. **Reset position** restores the layout and offsets. It leaves hidden buttons hidden. Bind **Open QuickStack & Craft Settings** before hiding the controls.

## Find items and review a transfer

Open the magnifying glass and type part of an item name or ID. **In storage** counts items by type. Select an item to outline the containers that hold it. If there is one result, you can also press Enter. Searching leaves your inventory and storage unchanged.

**Last move** lists up to eight examples from the most recent transfer in this world. Select a row to highlight that item's location. When a transfer involves several containers, **Highlight all** outlines every location from the transfer, including any without a row. Quick Stack and Dump show destinations. Restock shows sources.

Under **Settings → Appearance**, choose the destination outline color, opacity and duration. Turn off item movement to keep the outlines and counts without the flying items.

## Craft from nearby storage

Choose a recipe in the vanilla recipe book, JEI or EMI. Click to fill the grid for one craft, or Shift-click for the largest batch your materials and stack limits allow. For example, nine iron ingots and six sticks can fill the grid for three iron pickaxes. Take the results from the output slot. If the grid cannot be filled, a message tells you what prevented it.

## Storage controls

The buttons on an **open container** act on its contents. They sit above the container or beside it when the window is tall. Quick Stack sends matching items to other nearby storage. Dump sends any items that fit. The open container cannot transfer to itself. Supported menus include vanilla chests, barrels, ender chests, shulker boxes, Iron Chests, Sophisticated Storage and Backpacks, Traveler's Backpack and Inmis.

**Upgraded stacks.** In [1.2.4](https://github.com/shikyo13/QuickStackCraft/releases/tag/v1.2.4), Quick Stack and Dump can move more than a normal stack from one slot per click. For example, open a chest holding 512 diamonds. If the only destination has room for three more, three move and 509 stay in the chest. The count appears while the storage menu is open. Very large stacks may take another click.

Nearby scans skip locked vanilla containers and unopened loot containers. Safe Storage Only avoids inventories such as machines and trash cans. The scanner recognizes common storage tags, Fabric Transfer API storage and Forge or NeoForge item handlers. Applied Energistics 2 and Refined Storage networks use their own terminals.

In **Settings**, adjust the search range and storage detection rules. Drag block items from JEI or EMI into the Storage Whitelist or Blacklist, or aim at a storage block and use the cycle shortcut. Each rule applies to every block of that type. In multiplayer, operators manage the lists.

## In-game tutorial

The guide opens the first time you open your inventory in a world or on a server. Reopen it with the book in Settings. To jump to a specific lesson, hover over an inventory button and hold your forward key (W by default). The five chapters cover Inventory, Search, Crafting, Storage and Controls. Pause or drag the timeline to repeat a step.

## Supported versions

| Minecraft | Loaders |
| --- | --- |
| 1.20.1 | Fabric, Forge |
| 1.21.1 | Fabric, NeoForge |
| 1.21.4 | Fabric, NeoForge |

[Download a build for your version and loader](https://github.com/shikyo13/QuickStackCraft/releases).

## Installation

Install the matching mod and dependencies on your client and server. In multiplayer, the server handles item movement and access checks.

### Dependencies
- [Architectury API](https://modrinth.com/mod/architectury-api) (required)
- [Fabric API](https://modrinth.com/mod/fabric-api) (Fabric only)
- [JEI](https://modrinth.com/mod/jei) (optional - recipe viewer crafting and whitelist/blacklist drag-and-drop)
- [EMI](https://modrinth.com/mod/emi) (optional on Minecraft 1.20.1 and 1.21.1 - recipe viewer crafting and whitelist/blacklist drag-and-drop)
- [ItemLocks](https://www.curseforge.com/minecraft/mc-mods/itemlocks) (optional - external slot-lock compatibility)
- [Sophisticated Backpacks](https://www.curseforge.com/minecraft/mc-mods/sophisticated-backpacks) (optional - direct open-backpack transfers)
- [Mod Menu](https://modrinth.com/mod/modmenu) (optional on Fabric - opens the built-in settings screen from the mod list)

## Keybinds

The inventory buttons work immediately. Q, R and D are button labels. Set shortcuts under **Options → Controls → Key Binds → QuickStack & Craft**. All eight start unbound.

| Action | When to use it |
| --- | --- |
| Quick Stack Nearby | Send matching items to storage. |
| Quick Stack Hovered Stack | Send just the stack under the pointer. |
| Restock Partial Stacks | Refill existing stacks. |
| Dump Unlocked Items | Put away unlocked items. |
| Search Nearby Items | Open the search window while in the world. |
| Preview Nearby Storage | Outline eligible storage in range. |
| Cycle Storage Block Whitelist / Blacklist | Change the rule for a block type. |
| Open QuickStack & Craft Settings | Open settings even if the buttons are hidden. |

## Building

```bash
git clone https://github.com/shikyo13/QuickStackCraft.git
cd QuickStackCraft
git checkout mc/1.21.1  # or mc/1.20.1 / mc/1.21.4
./gradlew build
```

Release builds use JDK 21. The 1.20.1 branch targets Java 17 and the 1.21 branches target Java 21. Find the two installable JARs in `build/release/`. Choose the file named `quickstackcraft-<loader>-<minecraft-version>-<mod-version>.jar` for your loader and Minecraft version.

## Links

- [Roadmap](ROADMAP.md)
- [CurseForge](https://www.curseforge.com/minecraft/mc-mods/quickstack-craft)
- [Modrinth](https://modrinth.com/mod/quickstack-craft)
- [Video Showcase](https://youtu.be/vIWhbJHEjQw)
- [Source](https://github.com/shikyo13/QuickStackCraft)
- [Website](https://zeronexus.net/mods.php)
- [Issues](https://github.com/shikyo13/QuickStackCraft/issues)
- [Ask a question on Discord](https://discord.gg/P82Rt5xS6e)
- [Buy Me a Coffee](https://buymeacoffee.com/zerotheabsolute)

## License

[QuickStackCraft Source Available License](LICENSE). This is a proprietary source-available license, not an open-source license. Forks, modified builds, competing project pages, mirrors, reuploads, and other redistribution require explicit written authorization identifying the authorized project and recipient. Modpacks may reference official CurseForge or Modrinth releases but may not bundle or rehost the mod. GitHub's mandatory public-repository terms may separately permit viewing and service-level forking only within their stated scope. Earlier releases remain governed by the license distributed with them.
