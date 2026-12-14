package net.zeronexus.quickstackcraft.network;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlaceGhostRecipePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.zeronexus.quickstackcraft.QuickStackCraft;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.zeronexus.quickstackcraft.client.ClientFavoritesCache;
import net.zeronexus.quickstackcraft.client.ContainerHighlightRenderer;
import net.zeronexus.quickstackcraft.client.NearbyItemsCache;
import net.zeronexus.quickstackcraft.config.QuickStackSettings;
import net.zeronexus.quickstackcraft.logic.ContainerScanner;
import net.zeronexus.quickstackcraft.logic.CraftFromNearbyLogic;
import net.zeronexus.quickstackcraft.logic.InventoryTransferService;
import net.zeronexus.quickstackcraft.logic.InventoryRestockService;
import net.zeronexus.quickstackcraft.logic.FavoritesManager;
import net.zeronexus.quickstackcraft.logic.OpenContainerSource;
import net.zeronexus.quickstackcraft.logic.StorageListState;
import net.zeronexus.quickstackcraft.logic.StorageBlockLists;
import net.zeronexus.quickstackcraft.logic.TransferResult;
import net.zeronexus.quickstackcraft.logic.TutorialProgressManager;
import net.zeronexus.quickstackcraft.util.ContainerAccess;
import net.zeronexus.quickstackcraft.util.BlockSelection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class ModNetworking {

    private static final Logger LOGGER = LoggerFactory.getLogger(QuickStackCraft.MOD_ID);
    private static final int CLIENTBOUND_PACKET_COUNT = 7;
    private static final boolean DEFAULT_SKIP_HOTBAR = true;
    private static final boolean DEFAULT_INCLUDE_ENTITIES = true;
    private static long configRevision;

    private ModNetworking() {}

    public static void register() {
        // C2S: player inventory transfer actions
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                InventoryActionC2SPacket.TYPE,
                InventoryActionC2SPacket.CODEC,
                ModNetworking::handleInventoryAction
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                QuickStackSlotC2SPacket.TYPE,
                QuickStackSlotC2SPacket.CODEC,
                ModNetworking::handleQuickStackSlot
        );

        // C2S/S2C: in-game configuration screen
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                ConfigRequestC2SPacket.TYPE,
                ConfigRequestC2SPacket.CODEC,
                ModNetworking::handleConfigRequest
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                ConfigSaveC2SPacket.TYPE,
                ConfigSaveC2SPacket.CODEC,
                ModNetworking::handleConfigSave
        );
        // C2S: transfer from an open supported storage screen
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                OpenContainerTransferC2SPacket.TYPE,
                OpenContainerTransferC2SPacket.CODEC,
                ModNetworking::handleOpenContainerTransfer
        );

        // C2S: preview nearby storage or edit the selected block type
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                StorageListActionC2SPacket.TYPE,
                StorageListActionC2SPacket.CODEC,
                ModNetworking::handleStorageListAction
        );
        // C2S: server-validated recipe transfer from recipe viewers and the vanilla book
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                RecipeTransferC2SPacket.TYPE,
                RecipeTransferC2SPacket.CODEC,
                ModNetworking::handleRecipeTransfer
        );

        // C2S: Toggle Favorite
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                FavoriteToggleC2SPacket.TYPE,
                FavoriteToggleC2SPacket.CODEC,
                ModNetworking::handleFavoriteToggle
        );

        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                TutorialSeenC2SPacket.TYPE,
                TutorialSeenC2SPacket.CODEC,
                ModNetworking::handleTutorialSeen
        );

        // C2S: Nearby Items Scan (for JEI availability)
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                NearbyItemsScanC2SPacket.TYPE,
                NearbyItemsScanC2SPacket.CODEC,
                ModNetworking::handleNearbyItemsScan
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.C2S,
                LocateItemC2SPacket.TYPE,
                LocateItemC2SPacket.CODEC,
                ModNetworking::handleLocateItem
        );

        registerClientboundPackets();
    }

    private static void registerClientboundPackets() {
        if (Platform.getEnvironment() == Env.CLIENT) {
            registerClientboundReceivers();
            LOGGER.info("Registered {} clientbound packet receivers", CLIENTBOUND_PACKET_COUNT);
            return;
        }

        NetworkManager.registerS2CPayloadType(ConfigSyncS2CPacket.TYPE, ConfigSyncS2CPacket.CODEC);
        NetworkManager.registerS2CPayloadType(
                StorageListFeedbackS2CPacket.TYPE, StorageListFeedbackS2CPacket.CODEC);
        NetworkManager.registerS2CPayloadType(FavoriteSyncS2CPacket.TYPE, FavoriteSyncS2CPacket.CODEC);
        NetworkManager.registerS2CPayloadType(TutorialStatusS2CPacket.TYPE, TutorialStatusS2CPacket.CODEC);
        NetworkManager.registerS2CPayloadType(NearbyItemsSyncS2CPacket.TYPE, NearbyItemsSyncS2CPacket.CODEC);
        NetworkManager.registerS2CPayloadType(
                ContainerHighlightS2CPacket.TYPE, ContainerHighlightS2CPacket.CODEC);
        NetworkManager.registerS2CPayloadType(
                StorageTransferS2CPacket.TYPE, StorageTransferS2CPacket.CODEC);
        LOGGER.info("Registered {} clientbound payload types for the dedicated server", CLIENTBOUND_PACKET_COUNT);
    }

    private static void registerClientboundReceivers() {
        NetworkManager.registerReceiver(
                NetworkManager.Side.S2C,
                ConfigSyncS2CPacket.TYPE,
                ConfigSyncS2CPacket.CODEC,
                ModNetworking::handleConfigSync
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.S2C,
                StorageListFeedbackS2CPacket.TYPE,
                StorageListFeedbackS2CPacket.CODEC,
                ModNetworking::handleStorageListFeedback
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.S2C,
                FavoriteSyncS2CPacket.TYPE,
                FavoriteSyncS2CPacket.CODEC,
                ModNetworking::handleFavoriteSync
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.S2C,
                TutorialStatusS2CPacket.TYPE,
                TutorialStatusS2CPacket.CODEC,
                ModNetworking::handleTutorialStatus
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.S2C,
                NearbyItemsSyncS2CPacket.TYPE,
                NearbyItemsSyncS2CPacket.CODEC,
                ModNetworking::handleNearbyItemsSync
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.S2C,
                ContainerHighlightS2CPacket.TYPE,
                ContainerHighlightS2CPacket.CODEC,
                ModNetworking::handleContainerHighlight
        );
        NetworkManager.registerReceiver(
                NetworkManager.Side.S2C,
                StorageTransferS2CPacket.TYPE,
                StorageTransferS2CPacket.CODEC,
                ModNetworking::handleStorageTransfer
        );
    }

    private static void handleConfigRequest(ConfigRequestC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            syncConfigToPlayer(player, packet.requestId(), ConfigSyncS2CPacket.SyncReason.RESPONSE);
        });
    }

    private static void handleConfigSave(ConfigSaveC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            if (rejectUnauthorizedStorageEdit(player)) {
                syncConfigToPlayer(player, packet.requestId(), ConfigSyncS2CPacket.SyncReason.REJECTED);
                return;
            }
            if (packet.baseRevision() != configRevision) {
                player.displayClientMessage(Component.translatable("quickstackcraft.message.config_changed"), true);
                syncConfigToPlayer(player, packet.requestId(), ConfigSyncS2CPacket.SyncReason.REJECTED);
                return;
            }

            QuickStackSettings.apply(packet.settings());
            StorageBlockLists.replace(packet.includedTargets(), packet.excludedTargets());
            configRevision++;
            player.displayClientMessage(Component.translatable("quickstackcraft.message.config_saved"), true);
            syncConfigToPlayer(player, packet.requestId(), ConfigSyncS2CPacket.SyncReason.SAVED);
        });
    }

    private static void handleConfigSync(ConfigSyncS2CPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            net.zeronexus.quickstackcraft.client.QuickStackConfigScreen.receive(packet);
        });
    }

    private static void handleInventoryAction(
            InventoryActionC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            if (player.isSpectator()) {
                return;
            }
            List<ContainerAccess> containers = nearbyStorage(player);

            boolean restocking = packet.action() == InventoryActionC2SPacket.Action.RESTOCK;
            boolean dumping = packet.action() == InventoryActionC2SPacket.Action.DUMP;
            TransferResult result;
            if (restocking) {
                result = InventoryRestockService.restockPlayerInventory(
                        player, containers,
                        slot -> FavoritesManager.isFavorited(player, slot) || packet.protects(slot));
            } else {
                InventoryTransferService.DepositMode mode = dumping
                        ? InventoryTransferService.DepositMode.ANY_STORAGE
                        : InventoryTransferService.DepositMode.MATCHING_STORAGE;
                result = InventoryTransferService.movePlayerInventory(
                        player, containers, DEFAULT_SKIP_HOTBAR,
                        slot -> FavoritesManager.isFavorited(player, slot) || packet.protects(slot),
                        mode);
            }

            player.containerMenu.broadcastChanges();

            if (result.didSomething()) {
                String messageKey = restocking
                        ? "quickstackcraft.message.restock"
                        : dumping
                                ? "quickstackcraft.message.dump"
                                : "quickstackcraft.message.quick_stack";
                player.displayClientMessage(transferMessage(messageKey, result), true);
                sendHighlights(player, result, restocking
                        ? ContainerHighlightS2CPacket.HighlightKind.SOURCE
                        : ContainerHighlightS2CPacket.HighlightKind.DESTINATION);
            } else {
                String messageKey = restocking
                        ? "quickstackcraft.message.nothing_to_restock"
                        : dumping
                                ? "quickstackcraft.message.nothing_to_dump"
                                : "quickstackcraft.message.nothing_to_stack";
                player.displayClientMessage(Component.translatable(messageKey), true);
            }
        });
    }

    private static void handleQuickStackSlot(QuickStackSlotC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            net.minecraft.world.inventory.AbstractContainerMenu activeMenu = player.containerMenu;
            int selectedSlot = packet.inventorySlot();
            if (player.isSpectator() || selectedSlot < 0 || selectedSlot >= 36
                    || activeMenu.containerId != packet.containerId() || !activeMenu.stillValid(player)) {
                return;
            }
            if (activeMenu.getStateId() != packet.stateId()) {
                player.displayClientMessage(Component.translatable("quickstackcraft.message.inventory_changed"), true);
                return;
            }
            if (!activeMenu.getCarried().isEmpty()) {
                player.displayClientMessage(Component.translatable("quickstackcraft.message.cursor_occupied"), true);
                return;
            }
            boolean accessible = activeMenu.slots.stream().anyMatch(slot -> slot.container == player.getInventory()
                    && slot.getContainerSlot() == selectedSlot && slot.isActive() && slot.mayPickup(player));
            if (!accessible || player.getInventory().getItem(selectedSlot).isEmpty()) {
                return;
            }
            if (FavoritesManager.isFavorited(player, selectedSlot) || packet.protects(selectedSlot)) {
                player.displayClientMessage(Component.translatable("quickstackcraft.message.stack_locked"), true);
                return;
            }
            List<ContainerAccess> containers = nearbyStorage(player);
            if (containers.isEmpty()) {
                player.displayClientMessage(Component.translatable("quickstackcraft.message.no_nearby_storage"), true);
                return;
            }
            TransferResult result = InventoryTransferService.movePlayerInventory(player, containers, false,
                    slot -> slot != selectedSlot, InventoryTransferService.DepositMode.MATCHING_STORAGE);
            activeMenu.broadcastChanges();
            if (result.didSomething()) {
                player.displayClientMessage(transferMessage("quickstackcraft.message.quick_stack", result), true);
                sendHighlights(player, result, ContainerHighlightS2CPacket.HighlightKind.DESTINATION);
            } else {
                player.displayClientMessage(Component.translatable("quickstackcraft.message.hovered_stack_no_room"), true);
            }
        });
    }

    private static void handleFavoriteToggle(FavoriteToggleC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            int slot = packet.slot();

            // Validate slot range (main inventory: 0-35)
            if (slot < 0 || slot >= 36) return;

            FavoritesManager.toggle(player, slot);

            // Sync updated favorites back to client
            Set<Integer> favorites = FavoritesManager.getAll(player);
            NetworkManager.sendToPlayer(player, new FavoriteSyncS2CPacket(favorites));
        });
    }

    private static void handleFavoriteSync(FavoriteSyncS2CPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ClientFavoritesCache.update(packet.slots());
        });
    }

    private static void handleTutorialStatus(
            TutorialStatusS2CPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> net.zeronexus.quickstackcraft.client.tutorial.TutorialClientState
                .receiveStatus(packet.seen()));
    }

    private static void handleTutorialSeen(
            TutorialSeenC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> TutorialProgressManager.markSeen(context.getPlayer()));
    }

    private static void handleOpenContainerTransfer(
            OpenContainerTransferC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            net.minecraft.world.inventory.AbstractContainerMenu activeMenu = player.containerMenu;
            if (player.isSpectator()
                    || activeMenu.containerId != packet.containerId()
                    || !activeMenu.stillValid(player)) {
                return;
            }

            OpenContainerSource.Selection source = OpenContainerSource.select(activeMenu);
            if (source.isEmpty()) {
                player.displayClientMessage(Component.translatable("quickstackcraft.message.no_open_storage"), true);
                return;
            }

            List<ContainerAccess> containers = source.excludeOpenStorage(nearbyStorage(player));

            boolean allItems = packet.kind() == OpenContainerTransferC2SPacket.TransferKind.ALL_ITEMS;
            InventoryTransferService.DepositMode mode = allItems
                    ? InventoryTransferService.DepositMode.ANY_STORAGE
                    : InventoryTransferService.DepositMode.MATCHING_STORAGE;
            TransferResult result = InventoryTransferService.moveOpenContainer(
                    player, source.slots(), containers, mode);

            activeMenu.broadcastChanges();

            if (result.didSomething()) {
                String key = allItems ? "quickstackcraft.message.dump" : "quickstackcraft.message.quick_stack";
                player.displayClientMessage(transferMessage(key, result), true);
                sendHighlights(player, result, ContainerHighlightS2CPacket.HighlightKind.DESTINATION,
                        source.blockPositions().stream().findFirst().orElse(null), !source.blockPositions().isEmpty());
            } else {
                player.displayClientMessage(
                        Component.translatable(allItems
                                ? "quickstackcraft.message.nothing_to_dump"
                                : "quickstackcraft.message.nothing_to_stack"),
                        true);
            }
        });
    }

    private static void handleStorageListAction(
            StorageListActionC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            switch (packet.action()) {
                case SHOW_NEARBY -> outlineNearbyStorage(player);
                case CYCLE_LOOKED_AT -> cycleLookedAtStorageList(player);
            }
        });
    }

    private static void outlineNearbyStorage(ServerPlayer player) {
        List<ContainerAccess> containers = nearbyStorage(player);

        if (containers.isEmpty()) {
            player.displayClientMessage(Component.translatable("quickstackcraft.message.no_nearby_storage"), true);
            return;
        }

        NetworkManager.sendToPlayer(player, new ContainerHighlightS2CPacket(
                ContainerHighlightS2CPacket.HighlightKind.DESTINATION,
                blockTargets(containers), entityTargets(containers)));
        player.displayClientMessage(
                Component.translatable(containers.size() == 1
                        ? "quickstackcraft.message.preview_storage_result.one_container"
                        : "quickstackcraft.message.preview_storage_result", containers.size()), true);
    }

    private static void cycleLookedAtStorageList(ServerPlayer player) {
        if (rejectUnauthorizedStorageEdit(player)) {
            return;
        }

        BlockSelection target = BlockSelection.within(player, 6.0D).orElse(null);
        if (target == null) {
            player.displayClientMessage(Component.translatable("quickstackcraft.message.no_selected_block"), true);
            return;
        }

        if (!ContainerScanner.hasItemStorage(player.level(), target.position())) {
            player.displayClientMessage(Component.translatable("quickstackcraft.message.not_item_storage"), true);
            return;
        }

        StorageListState state = StorageBlockLists.cycle(target.blockId());
        configRevision++;
        NetworkManager.sendToPlayer(player, new StorageListFeedbackS2CPacket(
                target.position(), target.blockId(), state));
        player.displayClientMessage(Component.translatable(switch (state) {
            case WHITELISTED -> "quickstackcraft.message.storage_whitelisted";
            case BLACKLISTED -> "quickstackcraft.message.storage_blacklisted";
            case DEFAULT -> "quickstackcraft.message.storage_default";
        }, target.blockId().toString()), true);
    }

    private static void handleStorageListFeedback(
            StorageListFeedbackS2CPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> ContainerHighlightRenderer.onListStateFeedback(
                packet.blockPos(), packet.state()));
    }

    private static void handleRecipeTransfer(RecipeTransferC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            AbstractContainerMenu activeMenu = player.containerMenu;

            if (player.isSpectator()
                    || activeMenu.containerId != packet.containerId()
                    || !activeMenu.stillValid(player)
                    || !(activeMenu instanceof RecipeBookMenu recipeBookMenu)
                    || recipeBookMenu.getRecipeBookType() != RecipeBookType.CRAFTING
                    || !(activeMenu instanceof AbstractCraftingMenu craftingMenu)) {
                return;
            }

            RecipeManager recipeManager = player.getServer().getRecipeManager();
            RecipeHolder<?> holder;
            net.minecraft.world.item.crafting.display.RecipeDisplay display = null;
            boolean requireUnlockedRecipe;
            if (packet.displayId() != null) {
                RecipeManager.ServerDisplayInfo displayInfo =
                        recipeManager.getRecipeFromDisplay(packet.displayId());
                if (displayInfo == null) {
                    return;
                }
                holder = displayInfo.parent();
                display = displayInfo.display().display();
                requireUnlockedRecipe = true;
            } else if (packet.recipeId() != null) {
                var recipeKey = ResourceKey.create(Registries.RECIPE, packet.recipeId());
                holder = recipeManager.byKey(recipeKey).orElse(null);
                requireUnlockedRecipe = false;
            } else {
                return;
            }

            if (holder == null
                    || !(holder.value() instanceof CraftingRecipe recipe)
                    || (requireUnlockedRecipe && !player.getRecipeBook().contains(holder.id()))
                    || !canFitRecipe(recipe, craftingMenu.getGridWidth(), craftingMenu.getGridHeight())) {
                return;
            }

            List<ContainerAccess> containers = nearbyStorage(player);

            CraftFromNearbyLogic.CraftResult result = CraftFromNearbyLogic.execute(
                    player,
                    ingredientsForGrid(recipe, craftingMenu.getGridWidth(), craftingMenu.getGridHeight()),
                    craftingMenu.getInputGridSlots(),
                    containers,
                    slot -> FavoritesManager.isFavorited(player, slot) || packet.isLocked(slot),
                    packet.maxTransfer());

            boolean showPreview = result.missing() > 0 && display != null
                    && CraftFromNearbyLogic.clearGridForPreview(player, craftingMenu.getInputGridSlots(),
                            slot -> FavoritesManager.isFavorited(player, slot) || packet.isLocked(slot));
            activeMenu.broadcastChanges();

            if (showPreview) {
                player.connection.send(new ClientboundPlaceGhostRecipePacket(activeMenu.containerId, display));
            }
            Component feedback;
            if (result.isComplete()) {
                feedback = Component.translatable(result.crafts() == 1
                        ? "quickstackcraft.message.craft_ready.one_item"
                        : "quickstackcraft.message.craft_ready", result.crafts());
            } else if (result.gridFull()) {
                feedback = Component.translatable("quickstackcraft.message.craft_grid_full");
            } else if (result.missing() > 0) {
                feedback = Component.translatable(result.missing() == 1
                        ? "quickstackcraft.message.craft_missing.one"
                        : "quickstackcraft.message.craft_missing", result.missing());
            } else {
                feedback = Component.translatable("quickstackcraft.message.craft_no_ingredients");
            }
            player.displayClientMessage(feedback, true);
        });
    }

    private static boolean canFitRecipe(CraftingRecipe recipe, int gridWidth, int gridHeight) {
        PlacementInfo placementInfo = recipe.placementInfo();
        if (placementInfo.isImpossibleToPlace()) {
            return false;
        }

        if (recipe instanceof ShapedRecipe shaped) {
            return shaped.getWidth() <= gridWidth && shaped.getHeight() <= gridHeight;
        }

        return placementInfo.ingredients().size() <= gridWidth * gridHeight;
    }

    private static List<Optional<Ingredient>> ingredientsForGrid(
            CraftingRecipe recipe, int gridWidth, int gridHeight) {
        int gridSize = gridWidth * gridHeight;
        List<Optional<Ingredient>> grid = new java.util.ArrayList<>(gridSize);
        for (int i = 0; i < gridSize; i++) {
            grid.add(Optional.empty());
        }

        if (recipe instanceof ShapedRecipe shaped) {
            List<Optional<Ingredient>> ingredients = shaped.getIngredients();
            int recipeWidth = shaped.getWidth();
            int recipeHeight = shaped.getHeight();

            for (int row = 0; row < recipeHeight && row < gridHeight; row++) {
                for (int column = 0; column < recipeWidth && column < gridWidth; column++) {
                    int recipeIndex = row * recipeWidth + column;
                    int gridIndex = row * gridWidth + column;
                    if (recipeIndex < ingredients.size()) {
                        grid.set(gridIndex, ingredients.get(recipeIndex));
                    }
                }
            }
            return grid;
        }

        List<Ingredient> ingredients = recipe.placementInfo().ingredients();
        for (int i = 0; i < Math.min(ingredients.size(), gridSize); i++) {
            grid.set(i, Optional.of(ingredients.get(i)));
        }
        return grid;
    }

    private static final Map<ServerPlayer, Long> lastLocateTick = new java.util.WeakHashMap<>();

    private static void handleLocateItem(LocateItemC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            if (player.isSpectator() || !player.isAlive()) return;
            Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(packet.item()).orElse(null);
            if (item == null || item == net.minecraft.world.item.Items.AIR) return;
            long now = player.level().getGameTime();
            Long previous = lastLocateTick.get(player);
            if (previous != null && now >= previous && now - previous < 5) return;
            lastLocateTick.put(player, now);

            var found = new java.util.ArrayList<ContainerAccess>();
            long total = 0;
            for (ContainerAccess access : nearbyStorage(player)) {
                Container storage = access.container();
                long before = total;
                for (int i = 0, size = storage.getContainerSize(); i < size; i++) {
                    ItemStack stack = storage.getItem(i);
                    if (!stack.isEmpty() && stack.is(item)) total += stack.getCount();
                }
                if (total > before) found.add(access);
            }

            NetworkManager.sendToPlayer(player, new ContainerHighlightS2CPacket(
                    ContainerHighlightS2CPacket.HighlightKind.SOURCE, blockTargets(found), entityTargets(found)));
            if (found.isEmpty()) {
                player.displayClientMessage(Component.translatable("quickstackcraft.find.gone",
                        new ItemStack(item).getHoverName()), true);
                return;
            }
            ContainerAccess first = found.get(0);
            BlockPos pos = first.isBlockContainer() ? first.blockPos() : first.entity().blockPosition();
            player.displayClientMessage(Component.translatable("quickstackcraft.find.nearest",
                    new ItemStack(item).getHoverName(), total, pos.getX(), pos.getY(), pos.getZ()), true);
        });
    }

    private static void handleNearbyItemsScan(NearbyItemsScanC2SPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ServerPlayer player = (ServerPlayer) context.getPlayer();
            List<ContainerAccess> containers = nearbyStorage(player);

            Map<Item, Integer> available = new HashMap<>();
            for (ContainerAccess ca : containers) {
                Container c = ca.container();
                for (int i = 0; i < c.getContainerSize(); i++) {
                    ItemStack stack = c.getItem(i);
                    if (!stack.isEmpty()) {
                        available.merge(stack.getItem(), stack.getCount(),
                                (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
                    }
                }
            }

            NetworkManager.sendToPlayer(player, new NearbyItemsSyncS2CPacket(available));
        });
    }

    private static void handleNearbyItemsSync(NearbyItemsSyncS2CPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            NearbyItemsCache.update(packet.items());
        });
    }

    private static void handleContainerHighlight(ContainerHighlightS2CPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            ContainerHighlightRenderer.onHighlightReceived(
                    packet.kind(), packet.blockPositions(), packet.entityIds());
        });
    }

    private static Component transferMessage(String key, TransferResult result) {
        if (result.itemsMoved() == 1) return Component.translatable(key + ".one_item");
        if (result.containersUsed() == 1) return Component.translatable(key + ".one_container", result.itemsMoved());
        return Component.translatable(key, result.itemsMoved(), result.containersUsed());
    }

    private static void handleStorageTransfer(StorageTransferS2CPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> ContainerHighlightRenderer.onTransfer(packet));
    }

    private static void sendHighlights(ServerPlayer player, TransferResult result,
                                       ContainerHighlightS2CPacket.HighlightKind kind) {
        sendHighlights(player, result, kind, null, true);
    }

    private static void sendHighlights(ServerPlayer player, TransferResult result,
                                       ContainerHighlightS2CPacket.HighlightKind kind,
                                       BlockPos origin, boolean knownOrigin) {
        if (result.blockPositions().isEmpty() && result.entityIds().isEmpty()) return;
        var highlights = new ContainerHighlightS2CPacket(kind, result.blockPositions(), result.entityIds());
        if (knownOrigin && !result.samples().isEmpty()
                && NetworkManager.canPlayerReceive(player, StorageTransferS2CPacket.TYPE.id())) {
            NetworkManager.sendToPlayer(player, new StorageTransferS2CPacket(highlights, origin, result.samples()));
        } else {
            NetworkManager.sendToPlayer(player, highlights);
        }
    }

    private static List<BlockPos> blockTargets(List<ContainerAccess> containers) {
        List<BlockPos> positions = new java.util.ArrayList<>();
        for (ContainerAccess access : containers) {
            if (access.isBlockContainer()) {
                positions.add(access.blockPos());
            }
        }
        return positions;
    }

    private static List<Integer> entityTargets(List<ContainerAccess> containers) {
        List<Integer> ids = new java.util.ArrayList<>();
        for (ContainerAccess access : containers) {
            if (access.entity() != null) {
                ids.add(access.entity().getId());
            }
        }
        return ids;
    }

    /**
     * Send current favorites to a player (call on login/respawn).
     */
    public static void syncFavoritesToPlayer(ServerPlayer player) {
        Set<Integer> favorites = FavoritesManager.getAll(player);
        NetworkManager.sendToPlayer(player, new FavoriteSyncS2CPacket(favorites));
    }

    public static void syncTutorialToPlayer(ServerPlayer player) {
        NetworkManager.sendToPlayer(player,
                new TutorialStatusS2CPacket(TutorialProgressManager.hasSeen(player)));
    }

    public static void syncConfigToPlayer(ServerPlayer player) {
        syncConfigToPlayer(player, 0L, ConfigSyncS2CPacket.SyncReason.INITIAL);
    }

    public static void markConfigChanged() {
        configRevision++;
    }

    private static List<ContainerAccess> nearbyStorage(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive()) return List.of();
        return ContainerScanner.findNearby(
                player.level(), player.position(), QuickStackSettings.searchRadius, DEFAULT_INCLUDE_ENTITIES);
    }

    private static boolean rejectUnauthorizedStorageEdit(ServerPlayer player) {
        if (player.hasPermissions(2)) {
            return false;
        }
        player.displayClientMessage(
                Component.translatable("quickstackcraft.message.no_permission"), true);
        return true;
    }

    private static void syncConfigToPlayer(
            ServerPlayer player, long requestId, ConfigSyncS2CPacket.SyncReason reason) {
        NetworkManager.sendToPlayer(player, new ConfigSyncS2CPacket(
                QuickStackSettings.snapshot(),
                StorageBlockLists.whitelist(),
                StorageBlockLists.blacklist(),
                player.hasPermissions(2),
                configRevision,
                requestId,
                reason));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(QuickStackCraft.MOD_ID, path);
    }
}
