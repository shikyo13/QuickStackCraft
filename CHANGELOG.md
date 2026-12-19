# Changelog

## 1.2.4

- Quick Stack and Dump can transfer more than one normal stack per slot from an open container. This includes upgraded chests and backpacks with room for hundreds of items per slot.
- Transfers check how many items actually left the source and how many fit in the destination. If a slot refills or changes items during a transfer, the operation stops pulling from that slot.
- The number of items moved is now visible in supported custom storage menus while they are open.

## 1.2.3

- Fixed an item loss bug when using Quick Stack or Dump from an open Sophisticated Storage double chest. Neither half can receive items from the same chest.
- Dump respects the same nesting restrictions as the shulker box menu.
- Nearby crafting and restocking count a double chest once. Transfers account for storage that accepts or releases only part of a stack.

## 1.2.2

- Open the magnifying glass to search nearby storage by item name or ID. Choose a result to highlight the containers holding that item.
- Open **Last move** to trace the most recent transfer. Select an item to see its location, or use **Highlight all** to outline every container involved.
- Hover over Quick Stack, Restock or Dump to preview the affected stacks. To send just one stack, assign **Quick Stack Hovered Stack** in Controls.
- Move all five controls above the inventory or keep them inside. The smaller gear and search buttons sit apart from the transfer buttons. You can position the controls for open storage separately.
- Adjust outlines and item movement under **Appearance**. Open the tutorial book in Settings for updated lessons on inventory, search, crafting, storage and controls.
- If Dump moves nothing, the message now suggests checking locks and storage capacity.
- Crafting feedback explains missing ingredients and blocked transfers. Nearby storage checks skip locked vanilla containers and unopened loot.

## 1.2.0

- Show items moving to and from nearby storage after successful transfers. Appearance includes a preview and a switch for item movement.
- Count matching items once per container for each stack while preserving the priority of fuller containers.
- Refresh nearby ingredient counts after transfers and skip recipe updates when those counts stay the same.

## 1.1.2

- JEI's recipe transfer button now marks ingredients that are missing from both the inventory and nearby storage in red, matching JEI's own behavior, instead of only showing a tooltip.

## 1.1.1

- Fixed Forge 1.20.1 dedicated servers crashing at startup by loading client-only settings during mod initialization. Released for Forge 1.20.1 only and included in 1.1.2 for every version.

## 1.1.0

- Added hover-and-hold access to the animated guide, using the player's forward key.
- Added a Controls chapter demonstrating the hovered-stack shortcut and button placement, visibility, and reset settings.
- Added a draggable timeline with keyboard seeking, shorter chapter labels, and consistent pause and replay controls.
- Pause singleplayer while the guide is open, and keep its controls visible at larger GUI scales.
- Put native lock information inside the item tooltip so it no longer overlaps the item name.
- Added a Buttons settings tab with independent visibility and exact pixel offsets for inventory and open-storage controls.
- Added an optional Quick Stack Hovered Stack keybind. It moves only the selected player-inventory stack, respects slot locks and leaves the cursor stack untouched.
- Kept toolbars attached to the inventory when the recipe book shifts the screen, and kept moved buttons within the viewport.
- Added feedback for a locked stack, occupied cursor, changed inventory and matching storage without space.
- Fixed the executable permission on the Gradle wrapper so the documented build command works on macOS and Linux.
- Added Restock Partial Stacks, which fills existing unlocked inventory and hotbar stacks from nearby storage without occupying empty slots.
- Added a compact R inventory control and an unbound Restock key under the QuickStack & Craft controls category.
- Added cyan source-storage outlines and action-bar feedback for successful restocks.
- Expanded direct open-storage Q/D transfers to vanilla chest-style menus, shulker boxes, Traveler's Backpack, and Inmis while retaining Sophisticated support.
- Added active-menu validation and source exclusion so stale packets are ignored and an open storage block cannot transfer into itself.
- Added a Restock segment to the animated tutorial using the same toolbar layout, lock marker, and highlight palette as the live interface.
- Kept AE2 and Refined Storage network blocks outside automatic targeting so their native storage models remain authoritative.
- Preserved feature parity across Fabric and NeoForge for Minecraft 1.21.1 and 1.21.4.

## 1.0.1

- Fixed Fabric dedicated servers crashing during startup while registering clientbound packets.
- Added safe automatic recognition for direct Ars Nouveau Repository blocks without targeting aggregate storage networks.

## 1.0.0

- Rebuilt the in-game settings around General, Storage Whitelist / Blacklist, and Appearance tabs with responsive layouts, localized storage names, block icons, tooltips, color swatches, and save-on-close behavior.
- Made JEI and EMI sidebars available on the Whitelist / Blacklist settings page for universal block-type drag-and-drop.
- Added compact Q, D, and Settings controls to the inventory plus icon controls on supported storage screens.
- Added three deterministic animated tutorial chapters for Quick Stack / Dump / Locks, Craft Nearby, and Whitelist / Blacklist / Preview, using the live toolbar geometry and highlight palette.
- Clearly separates the Preview hotkey from the Whitelist / Blacklist hotkey inside the final chapter and increases every caption hold for comfortable reading.
- Anchored the animated chest by its complete projected model bounds, corrected its depth orientation, and added an explicit first-inventory notice with replay guidance.
- Removed tutorial player-model overdraw and corrected crafting-table layering and model-aligned storage outlines.
- Added an author-captured Minecraft forest backdrop and rebuilt the tutorial recipe lookup from runtime vanilla GUI sprites and item rendering.
- Added once-per-player, per-save tutorial progress with permanent replay access from Settings.
- Added the `Default -> Whitelisted -> Blacklisted -> Default` list cycle with green, red, and cyan world feedback.
- Added a native corner lock icon, source-aware tooltip, and conflict-free ItemLocks gesture handling.
- Moved highlight appearance preferences to client-local configuration.
- Added a focused About page and repaired live appearance color selection and preview.
- Added revisioned, permission-aware server settings synchronization so delayed packets cannot overwrite active edits.
- Preserved Fabric and NeoForge parity for Minecraft 1.21.1 and 1.21.4 without adding a required dependency.
