package net.coreprotect.listener;

import net.coreprotect.consumer.Queue;
import net.coreprotect.neoforge.NeoPlatform;
import net.coreprotect.utility.ItemUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers the NeoForge event handlers that feed the consumer queue.
 *
 * <p>Every handler mirrors one of the original plugin's Bukkit listeners; further listeners
 * (containers, entity kills, item transactions, hoppers, dispensers, natural block changes...)
 * are ported in the following batch.
 */
public class ListenerHandler {

    /** Session action ids used by the session table. */
    public static final int SESSION_LOGIN = 1;
    public static final int SESSION_LOGOUT = 0;

    /** Block position of the container a player is about to open. */
    private static final Map<UUID, BlockPos> CONTAINER_POS = new ConcurrentHashMap<>();
    /** Snapshot taken when a container was opened. */
    private static final Map<UUID, ContainerSnapshot> OPEN_CONTAINERS = new ConcurrentHashMap<>();
    /**
     * Game tick of the last inspector lookup per player.
     *
     * <p>NeoForge fires {@code RightClickBlock} once per hand (and again in some interaction
     * flows), so the inspector output is de-duplicated per tick.
     */
    private static final Map<UUID, Long> LAST_INSPECT_TICK = new ConcurrentHashMap<>();

    private record ContainerSnapshot(String world, BlockPos pos, ServerLevel level, ItemStack[] contents) {
    }

    public ListenerHandler(Object plugin) {
        NeoForge.EVENT_BUS.register(this);
    }

    public static void registerNetworking() {
        NeoPlatform.LOGGER.debug("[CoreProtect] Networking API is not available in the NeoForge port yet.");
    }

    public static void unregisterNetworking() {
        // Nothing to unregister yet.
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        final BlockPos pos = event.getPos();
        final BlockState state = event.getState();
        Queue.queueBlockBreak(player, level, pos, state);
    }

    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        final BlockPos pos = event.getPos();
        Queue.queueBlockPlace(player, level, pos, event.getPlacedBlock());
    }

    @SubscribeEvent
    public void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Queue.queueSession(player, level, player.blockPosition(), SESSION_LOGIN);
    }

    @SubscribeEvent
    public void onPlayerQuit(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Queue.queueSession(player, level, player.blockPosition(), SESSION_LOGOUT);
    }

    @SubscribeEvent
    public void onServerChat(ServerChatEvent event) {
        final ServerPlayer player = event.getPlayer();
        if (player == null) {
            return;
        }
        Queue.queuePlayerChat(player, event.getRawText());
    }

    /** Remembers which container block the player right-clicks, so the open/close diff knows the position. */
    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // Only the main hand: the event also fires for the off hand.
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) {
            return;
        }
        final BlockPos pos = event.getPos();

        // Inspector: right-clicking a block prints its history.
        final String inspectorKey = player.getGameProfile().getName().toLowerCase(java.util.Locale.ROOT);
        if (Boolean.TRUE.equals(net.coreprotect.config.ConfigHandler.inspecting.get(inspectorKey))) {
            final long gameTime = level.getGameTime();
            final Long lastTick = LAST_INSPECT_TICK.get(player.getUUID());
            if (lastTick == null || lastTick != gameTime) {
                LAST_INSPECT_TICK.put(player.getUUID(), gameTime);
                showBlockHistory(player, level, pos);
            }
        }

        if (level.getBlockEntity(pos) instanceof Container) {
            CONTAINER_POS.put(player.getUUID(), pos.immutable());
        }
    }

    /** Prints the block history of a position for the inspector. */
    private void showBlockHistory(ServerPlayer player, ServerLevel level, BlockPos pos) {
        final var rows = net.coreprotect.database.Lookup.performPositionLookup(
                level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ(), 20);

        net.coreprotect.utility.Chat.sendMessage(player, net.coreprotect.utility.Color.WHITE
                + "----- " + net.coreprotect.utility.Color.DARK_AQUA
                + net.coreprotect.language.Phrase.build(net.coreprotect.language.Phrase.LOOKUP_HEADER, "CoreProtect")
                + net.coreprotect.utility.Color.WHITE + " (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()
                + ") -----");

        if (rows.isEmpty()) {
            net.coreprotect.utility.Chat.sendMessage(player, net.coreprotect.utility.Color.WHITE
                    + net.coreprotect.language.Phrase.build(net.coreprotect.language.Phrase.NO_DATA_LOCATION));
            return;
        }

        for (var row : rows) {
            net.coreprotect.utility.Chat.sendMessage(player, net.coreprotect.utility.Color.GREY
                    + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date(row.time() * 1000L))
                    + net.coreprotect.utility.Color.WHITE + " | " + row.user()
                    + net.coreprotect.utility.Color.GREY + " | "
                    + net.coreprotect.model.action.LookupActions.getActionString(row.action())
                    + " " + row.blockName());
        }
    }

    @SubscribeEvent
    public void onContainerOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        final BlockPos pos = CONTAINER_POS.get(player.getUUID());
        if (pos == null || !(level.getBlockEntity(pos) instanceof Container container)) {
            return;
        }
        OPEN_CONTAINERS.put(player.getUUID(), new ContainerSnapshot(
                level.dimension().location().toString(), pos, level, readContainer(container)));
    }

    @SubscribeEvent
    public void onContainerClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        final ContainerSnapshot snapshot = OPEN_CONTAINERS.remove(player.getUUID());
        CONTAINER_POS.remove(player.getUUID());
        if (snapshot == null) {
            return;
        }
        final ServerLevel level = snapshot.level();
        if (!(level.getBlockEntity(snapshot.pos()) instanceof Container container)) {
            return;
        }
        final ItemStack[] after = readContainer(container);
        Queue.queueContainerTransaction(player, level, snapshot.pos(), snapshot.contents(), after);
    }

    /** Logs items a player throws on the ground. */
    @SubscribeEvent
    public void onItemToss(ItemTossEvent event) {
        final net.minecraft.world.entity.player.Player tossedBy = event.getPlayer();
        final ItemEntity itemEntity = event.getEntity();
        if (!(tossedBy instanceof ServerPlayer player) || itemEntity == null
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        final ItemStack stack = itemEntity.getItem();
        Queue.queueItemTransaction(player, level, itemEntity.blockPosition(), stack,
                stack.getCount(), Queue.ACTION_REMOVED);
    }

    /** Logs entity deaths (player kills, mob kills and natural deaths). */
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        final LivingEntity entity = event.getEntity();
        if (entity == null || entity.level().isClientSide() || !(entity.level() instanceof ServerLevel level)) {
            return;
        }
        if (entity instanceof ServerPlayer) {
            return; // Player deaths are logged through the session/kill handling of the port.
        }

        String user = null;
        String uuid = null;
        final net.minecraft.world.entity.Entity killer = event.getSource().getEntity();
        if (killer instanceof ServerPlayer player) {
            user = NeoPlatform.playerName(player);
            uuid = NeoPlatform.playerUuid(player);
        }
        else if (killer instanceof LivingEntity living) {
            user = "#" + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                    .getKey(living.getType()).getPath();
        }
        else if (event.getSource().getDirectEntity() == null) {
            user = "#natural";
        }

        Queue.queueEntityKill(user, uuid, level, entity);
    }

    /** Logs items a player picks up. */
    @SubscribeEvent
    public void onItemPickup(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre event) {
        final net.minecraft.world.entity.player.Player picker = event.getPlayer();
        final ItemEntity itemEntity = event.getItemEntity();
        if (!(picker instanceof ServerPlayer player) || itemEntity == null
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        final ItemStack stack = itemEntity.getItem();
        Queue.queueItemTransaction(player, level, player.blockPosition(), stack, stack.getCount(),
                Queue.ACTION_PLACED);
    }

    /** Copies the contents of a container block entity. */
    private static ItemStack[] readContainer(Container container) {
        final ItemStack[] stacks = new ItemStack[container.getContainerSize()];
        for (int i = 0; i < stacks.length; i++) {
            stacks[i] = container.getItem(i).copy();
        }
        return ItemUtils.copyStacks(stacks);
    }

    // ---------------------------------------------------------------------
    // 阶段 8：指令记录、自然变化（爆炸 / 耕地踩踏）
    // ---------------------------------------------------------------------

    /** 玩家指令记录（NeoForge 的 CommandEvent，对应原版 PlayerCommandPreprocessEvent）。 */
    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        final net.minecraft.commands.CommandSourceStack source = event.getParseResults().getContext().getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // 原版 PlayerCommandPreprocessEvent#getMessage() 带前导 "/"，这里补上保持一致
        Queue.queuePlayerCommand(player, "/" + event.getParseResults().getReader().getString());
    }

    /** 爆炸炸掉的方块：TNT / 苦力怕 / 床 / 水晶 / 凋灵 ……（用户标记同原版：#tnt / #creeper / #explosion ...） */
    @SubscribeEvent
    public void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!net.coreprotect.config.Config.getGlobal().EXPLOSIONS) {
            return;
        }
        final String user = explosionUser(event.getExplosion());
        for (final BlockPos pos : event.getAffectedBlocks()) {
            final BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            Queue.queueBlockBreak(user, level, pos, state);
        }
    }

    /** 爆炸来源 -> 原版风格的 #用户名。 */
    private static String explosionUser(net.minecraft.world.level.Explosion explosion) {
        net.minecraft.world.entity.Entity entity = explosion.getDirectSourceEntity();
        if (entity == null) {
            entity = explosion.getIndirectSourceEntity();
        }
        if (entity == null) {
            return "#explosion";
        }
        if (entity instanceof net.minecraft.world.entity.item.PrimedTnt
                || entity instanceof net.minecraft.world.entity.vehicle.MinecartTNT) {
            return "#tnt";
        }
        if (entity instanceof net.minecraft.world.entity.monster.Creeper) {
            return "#creeper";
        }
        if (entity instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal) {
            return "#end_crystal";
        }
        if (entity instanceof net.minecraft.world.entity.boss.wither.WitherBoss
                || entity instanceof net.minecraft.world.entity.projectile.WitherSkull) {
            return "#wither";
        }
        if (entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
                || entity instanceof net.minecraft.world.entity.boss.EnderDragonPart) {
            return "#enderdragon";
        }
        if (entity instanceof net.minecraft.world.entity.projectile.Fireball fireball) {
            final net.minecraft.world.entity.Entity owner = fireball.getOwner();
            if (owner instanceof ServerPlayer player) {
                return player.getGameProfile().getName();
            }
            if (owner != null) {
                return "#" + entityTypePath(owner);
            }
            return "#explosion";
        }
        return "#" + entityTypePath(entity);
    }

    private static String entityTypePath(net.minecraft.world.entity.Entity entity) {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getKey(entity.getType()).getPath();
    }

    /** 踩踏耕地（BlockEvent.FarmlandTrampleEvent）：耕地 + 上方的作物一起记。 */
    @SubscribeEvent
    public void onFarmlandTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        final net.minecraft.world.entity.Entity entity = event.getEntity();
        final String user;
        final String uuid;
        if (entity instanceof ServerPlayer player) {
            if (!net.coreprotect.config.Config.getGlobal().BLOCK_BREAK) {
                return;
            }
            user = player.getGameProfile().getName();
            uuid = player.getUUID().toString();
        }
        else if (entity != null) {
            user = "#" + entityTypePath(entity);
            uuid = null;
        }
        else {
            return;
        }
        final BlockPos pos = event.getPos();
        Queue.queueBlockBreak(user, uuid, level, pos, event.getState());
        final BlockPos above = pos.above();
        final BlockState aboveState = level.getBlockState(above);
        if (!aboveState.isAir()) {
            Queue.queueBlockBreak(user, uuid, level, above, aboveState);
        }
    }

}
