package com.saqueadores.entity;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.awareness.AwarenessSettings;
import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.awareness.Indicator;
import com.saqueadores.awareness.IndicatorTracker;
import com.saqueadores.awareness.Perception;
import com.saqueadores.awareness.SuspicionTracker;
import com.saqueadores.camp.CampManager;
import com.saqueadores.camp.CampRole;
import com.saqueadores.entity.ai.CampFireGoal;
import com.saqueadores.entity.ai.CampGuardGoal;
import com.saqueadores.entity.ai.FollowLeaderGoal;
import com.saqueadores.entity.ai.GunAttackGoal;
import com.saqueadores.entity.ai.InvestigateGoal;
import com.saqueadores.entity.ai.PatrolGoal;
import com.saqueadores.entity.ai.PatrolRouteGoal;
import com.saqueadores.entity.ai.SearchGoal;
import com.saqueadores.loot.BackpackLoot;
import com.saqueadores.network.IndicatorPacket;
import com.saqueadores.network.ModNetwork;
import com.saqueadores.patrol.PatrolData;
import com.saqueadores.tacz.GunHandler;
import com.saqueadores.tacz.WeaponClass;
import com.saqueadores.tacz.WeaponLoadout;
import com.saqueadores.voice.Situation;
import com.saqueadores.voice.VoiceController;
import com.tacz.guns.api.item.IGun;
import java.util.HashMap;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/** El saqueador: bandido humano hostil que dispara con armas de TACZ y nota a los jugadores en tres estados. */
public class SaqueadorEntity extends PathfinderMob implements Enemy {
    public static final int VARIANTS = 4;

    private static final EntityDataAccessor<Boolean> DATA_SITTING =
            SynchedEntityData.defineId(SaqueadorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(SaqueadorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(SaqueadorEntity.class, EntityDataSerializers.INT);

    private final SuspicionTracker awareness;
    private final GunHandler gun = new GunHandler(this);
    private final VoiceController voice = new VoiceController(this);
    @Nullable
    private BlockPos home;
    private int perceptionCooldown;
    private boolean frozenForTest;

    /** Lo último que se le mandó a cada jugador sobre su indicador, y en qué tick. */
    private record Sent(Indicator indicator, int tick) {}

    private final IndicatorTracker indicators;
    private final Map<UUID, Sent> sentIndicators = new HashMap<>();
    /** Solo en el cliente: el indicador que ve este jugador, y el tick en que apareció. */
    private Indicator clientIndicator = Indicator.NONE;
    private int clientIndicatorTick;

    /** Grupo al que pertenece (null = suelto), si es el líder, si es una patrulla que aparece y desaparece sola. */
    @Nullable
    private UUID groupId;
    private boolean leader;
    private boolean patrol;
    private int slot;
    @Nullable
    private SaqueadorEntity cachedLeader;
    private int groupCooldown;
    private int patrolCooldown = 100;
    /** Campamento al que pertenece (posición del núcleo; null si no es de un campamento), rol y asiento. */
    @Nullable
    private BlockPos campPos;
    private CampRole campRole = CampRole.GUARDIA;
    private int campSeat;

    /** Mientras recibe un aviso de un compañero: no vuelve a avisar (así el aviso no se propaga en cadena). */
    private boolean receivingAllyAlert;

    public SaqueadorEntity(EntityType<? extends SaqueadorEntity> type, Level level) {
        super(type, level);
        this.awareness = new SuspicionTracker(level.isClientSide ? AwarenessSettings.defaults()
                : SaqueadoresConfig.COMMON.awareness());
        this.indicators = new IndicatorTracker(level.isClientSide ? 3.0
                : SaqueadoresConfig.COMMON.indicatorAlertSeconds.get());
        if (getNavigation() instanceof GroundPathNavigation nav) {
            nav.setCanOpenDoors(true);
        }
        this.xpReward = 10;
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        setDropChance(EquipmentSlot.CHEST, 0.0F);
        if (!level.isClientSide) {
            AttributeInstance hp = getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                hp.setBaseValue(SaqueadoresConfig.COMMON.maxHealth.get());
                setHealth(getMaxHealth());
            }
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 1.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE, 0);
        this.entityData.define(DATA_SITTING, false);
        this.entityData.define(DATA_VARIANT, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new GunAttackGoal(this));
        this.goalSelector.addGoal(3, new SearchGoal(this));
        this.goalSelector.addGoal(4, new InvestigateGoal(this));
        this.goalSelector.addGoal(5, new CampFireGoal(this));
        this.goalSelector.addGoal(5, new CampGuardGoal(this));
        this.goalSelector.addGoal(5, new PatrolRouteGoal(this));
        this.goalSelector.addGoal(5, new FollowLeaderGoal(this));
        this.goalSelector.addGoal(5, new PatrolGoal(this));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !isFrozenForTest() && state() == AwarenessState.TRANQUILO && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, SaqueadorEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Zombie.class, 10, true, false,
                z -> z.distanceToSqr(this) < 12 * 12));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        setVariant(getRandom().nextInt(VARIANTS));
        home = blockPosition();
        equipLoadout();
        if (getRandom().nextDouble() < SaqueadoresConfig.COMMON.backpackChance.get()) {
            setItemSlot(EquipmentSlot.CHEST, BackpackLoot.createBackpack(getRandom()));
        }
        return result;
    }

    /** Le da un arma al azar según los pesos de la configuración (de fuego de TACZ o cuerpo a cuerpo). */
    public void equipLoadout() {
        equipLoadout(WeaponLoadout.randomClass(getRandom()));
    }

    /** Le da un arma del tipo indicado. */
    public void equipLoadout(WeaponClass c) {
        ItemStack stack = WeaponLoadout.create(getRandom(), c);
        gun.equip(stack, c, SaqueadoresConfig.COMMON.magazines.get());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (home == null) {
            home = blockPosition();
        }
        if (--perceptionCooldown <= 0) {
            int interval = SaqueadoresConfig.COMMON.perceptionInterval.get();
            perceptionCooldown = interval;
            double seconds = interval / 20.0;
            Perception.sample(this, seconds);
            awareness.tick(seconds);
            updateState();
            updateIndicators(seconds);
            setAggressive(state() == AwarenessState.ALERTA || getTarget() != null);
        }
        if (isSitting() && (state() != AwarenessState.TRANQUILO || currentEnemy() != null)) {
            setSitting(false);
        }
        if (--groupCooldown <= 0) {
            groupCooldown = 20;
            updateGroup();
        }
        if (--patrolCooldown <= 0) {
            patrolCooldown = 100;
            checkPatrol();
        }
        gun.tick();
        LivingEntity enemy = currentEnemy();
        voice.tick(state(), enemy != null && getSensing().hasLineOfSight(enemy));
    }

    /** Copia el estado de la sospecha al dato sincronizado y avisa a la voz si cambió. */
    private void updateState() {
        AwarenessState before = state();
        AwarenessState after = awareness.state();
        if (before != after) {
            this.entityData.set(DATA_STATE, after.ordinal());
            voice.onStateChange(before, after);
            if (after == AwarenessState.ALERTA && !receivingAllyAlert) {
                alertAllies();
            }
        }
    }

    /** Avisa a los saqueadores cercanos dónde está el jugador que lo puso en ALERTA. */
    private void alertAllies() {
        Optional<UUID> target = awareness.target();
        int radius = SaqueadoresConfig.COMMON.allyAlertRadius.get();
        if (target.isEmpty() || radius <= 0) {
            return;
        }
        SuspicionTracker.Vec where = awareness.pointOfInterest().orElse(Perception.vec(position()));
        double r2 = (double) radius * radius;
        for (SaqueadorEntity other : level().getEntitiesOfClass(SaqueadorEntity.class, getBoundingBox().inflate(radius),
                o -> o != this && o.isAlive() && o.distanceToSqr(this) <= r2)) {
            other.receiveAllyAlert(target.get(), where);
        }
    }

    /** Un compañero avisa dónde está un jugador: ALERTA hacia él, sin volver a avisar a otros. */
    public void receiveAllyAlert(UUID player, SuspicionTracker.Vec where) {
        if (awareness.stateFor(player) == AwarenessState.ALERTA) {
            return;
        }
        awareness.alertFromAlly(player, where);
        receivingAllyAlert = true;
        try {
            updateState();
        } finally {
            receivingAllyAlert = false;
        }
    }

    // ---------- campamentos ----------

    public void joinCamp(BlockPos core, CampRole role, int seat) {
        this.campPos = core.immutable();
        this.campRole = role;
        this.campSeat = seat;
    }

    @Nullable
    public BlockPos campPos() {
        return campPos;
    }

    public CampRole campRole() {
        return campRole;
    }

    public int campSeat() {
        return campSeat;
    }

    public boolean isSitting() {
        return this.entityData.get(DATA_SITTING);
    }

    public void setSitting(boolean sitting) {
        if (sitting != isSitting()) {
            this.entityData.set(DATA_SITTING, sitting);
        }
    }

    // ---------- grupos y patrullas ----------

    /** Lo suma a un grupo. {@code slot} es su lugar en la fila detrás del líder. */
    public void joinGroup(UUID id, boolean isLeader, boolean isPatrol, int slot) {
        this.groupId = id;
        this.leader = isLeader;
        this.patrol = isPatrol;
        this.slot = slot;
    }

    @Nullable
    public UUID groupId() {
        return groupId;
    }

    public boolean isLeader() {
        return groupId != null && leader;
    }

    public boolean isPatrol() {
        return patrol;
    }

    public int slot() {
        return slot;
    }

    /** El líder de su grupo, si está cerca y vivo (null si es el líder o va suelto). */
    @Nullable
    public SaqueadorEntity groupLeader() {
        SaqueadorEntity l = cachedLeader;
        if (l != null && l.isAlive() && l.isLeader() && l.level() == level() && groupId != null
                && groupId.equals(l.groupId)) {
            return l;
        }
        return null;
    }

    /** Busca al líder; si no hay, el integrante con UUID menor pasa a serlo. */
    private void updateGroup() {
        if (groupId == null || leader) {
            cachedLeader = null;
            return;
        }
        if (groupLeader() != null) {
            return;
        }
        List<SaqueadorEntity> mates = level().getEntitiesOfClass(SaqueadorEntity.class, getBoundingBox().inflate(48),
                o -> o.isAlive() && groupId.equals(o.groupId));
        for (SaqueadorEntity m : mates) {
            if (m.leader) {
                cachedLeader = m;
                return;
            }
        }
        SaqueadorEntity first = mates.stream().min(Comparator.comparing(Entity::getUUID)).orElse(this);
        if (first == this) {
            leader = true;
            cachedLeader = null;
        }
    }

    /**
     * Patrulla: si nadie la ve hace rato y no hay jugadores cerca, desaparece. Si su patrulla ya no está en el
     * registro (venció mientras no estaba cargada), desaparece enseguida.
     */
    public void checkPatrol() {
        if (!patrol || groupId == null || !(level() instanceof ServerLevel server)) {
            return;
        }
        PatrolData data = PatrolData.get(server);
        long now = PatrolData.now(server);
        if (!data.registry().contains(groupId)) {
            discard();
            return;
        }
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        double r2 = Math.pow(cfg.contactRange.get(), 2);
        boolean near = server.players().stream().anyMatch(p -> !p.isSpectator() && p.distanceToSqr(this) <= r2);
        if (near || state() != AwarenessState.TRANQUILO) {
            data.touch(groupId, now);
            return;
        }
        if (data.registry().isExpired(groupId, now, cfg.patrolDespawnMinutes.get() * 1200L)) {
            data.remove(groupId);
            discard();
        }
    }

    /** Solo para pruebas. */
    public void setLeaderForTest(boolean isLeader) {
        this.leader = isLeader;
    }

    /** Calcula el indicador de cada jugador del mundo y se lo manda si cambió (solo a los que están cerca). */
    private void updateIndicators(double seconds) {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        int range = SaqueadoresConfig.COMMON.indicatorRange.get();
        double r2 = (double) range * range;
        AwarenessState overall = awareness.state();
        double alert = awareness.settings().alertThreshold();
        Set<UUID> present = new HashSet<>();
        for (ServerPlayer p : server.players()) {
            UUID id = p.getUUID();
            present.add(id);
            Indicator ind = indicators.update(id, awareness.stateFor(id), awareness.suspicion(id), alert, overall,
                    seconds);
            boolean near = range > 0 && !isInvisible() && p.distanceToSqr(this) <= r2;
            Indicator now = near ? ind : Indicator.NONE;
            Sent last = sentIndicators.get(id);
            int since = last == null ? Integer.MAX_VALUE : tickCount - last.tick();
            if (IndicatorTracker.needsSend(last == null ? null : last.indicator(), now, since)) {
                ModNetwork.send(p, new IndicatorPacket(getId(), now));
                sentIndicators.put(id, new Sent(now, tickCount));
            }
        }
        sentIndicators.keySet().retainAll(present);
        indicators.retainOnly(present);
    }

    /** Lo último que se le mandó a un jugador (para las pruebas); NONE si nada. */
    public Indicator indicatorSentTo(UUID player) {
        Sent s = sentIndicators.get(player);
        return s == null ? Indicator.NONE : s.indicator();
    }

    /** Solo en el cliente: llega un indicador nuevo del servidor. */
    public void setClientIndicator(Indicator indicator) {
        if (indicator.kind() != clientIndicator.kind()) {
            clientIndicatorTick = tickCount;
        }
        clientIndicator = indicator;
    }

    public Indicator clientIndicator() {
        return clientIndicator;
    }

    /** Ticks desde que apareció el indicador actual (para la animación). */
    public int clientIndicatorAge() {
        return tickCount - clientIndicatorTick;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.getEntity() instanceof Player p && Perception.isValidTarget(p)) {
            awareness.hit(p.getUUID(), Perception.vec(p.position()));
            updateState();
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            voice.say(Situation.HERIDO);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !isRemoved() && !dead) {
            voice.say(Situation.MUERTE);
            if (patrol && groupId != null && level() instanceof ServerLevel server) {
                PatrolData.get(server).memberDied(groupId);
            }
            if (campPos != null && level() instanceof ServerLevel server) {
                CampManager.memberDied(server, campPos);
            }
        }
        super.die(source);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        dropGunOnDeath(SaqueadoresConfig.COMMON.dropGunChance.get());
        dropBackpack();
    }

    /** Suelta la mochila que lleva, llena de botín. */
    public void dropBackpack() {
        ItemStack back = getItemBySlot(EquipmentSlot.CHEST);
        if (!BackpackLoot.isBackpack(back) || !(level() instanceof net.minecraft.server.level.ServerLevel server)) {
            return;
        }
        ItemStack copy = back.copy();
        BackpackLoot.fill(server, this, copy);
        setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        spawnAtLocation(copy);
    }

    /** Con la probabilidad dada, suelta el arma: la de fuego con a lo sumo un tercio de cargador. */
    public void dropGunOnDeath(double chance) {
        if (getMainHandItem().isEmpty() || getRandom().nextDouble() >= chance) {
            return;
        }
        if (!gun.hasGun()) {
            spawnAtLocation(getMainHandItem().copy());
            return;
        }
        ItemStack copy = gun.stack().copy();
        IGun g = IGun.getIGunOrNull(copy);
        if (g != null) {
            int max = Math.max(0, gun.magSize() / 3);
            g.setCurrentAmmoCount(copy, Math.min(g.getCurrentAmmoCount(copy), max));
        }
        spawnAtLocation(copy);
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return other instanceof SaqueadorEntity || super.isAlliedTo(other);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSq) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", variant());
        if (home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(home));
        }
        gun.save(tag);
        if (campPos != null) {
            tag.put("Campamento", NbtUtils.writeBlockPos(campPos));
            tag.putString("Rol", campRole.name());
            tag.putInt("Asiento", campSeat);
        }
        if (groupId != null) {
            tag.putUUID("Grupo", groupId);
            tag.putBoolean("Lider", leader);
            tag.putBoolean("Patrulla", patrol);
            tag.putInt("Puesto", slot);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getInt("Variant"));
        if (tag.contains("Home")) {
            home = NbtUtils.readBlockPos(tag.getCompound("Home"));
        }
        gun.load(tag);
        if (tag.contains("Campamento")) {
            campPos = NbtUtils.readBlockPos(tag.getCompound("Campamento"));
            try {
                campRole = CampRole.valueOf(tag.getString("Rol"));
            } catch (IllegalArgumentException ex) {
                campRole = CampRole.GUARDIA;
            }
            campSeat = tag.getInt("Asiento");
        }
        if (tag.hasUUID("Grupo")) {
            groupId = tag.getUUID("Grupo");
            leader = tag.getBoolean("Lider");
            patrol = tag.getBoolean("Patrulla");
            slot = tag.getInt("Puesto");
        }
    }

    /** Lo llama el arma al empezar a recargar (las voces llegan en la etapa 2). */
    public void onStartReload() {
        voice.say(Situation.RECARGA);
    }

    /** El enemigo actual: el jugador en ALERTA, o si no, el mob que lo ataca o al que ataca (zombis). */
    @Nullable
    public LivingEntity currentEnemy() {
        Optional<UUID> t = awareness.target();
        if (t.isPresent()) {
            Player p = level().getPlayerByUUID(t.get());
            if (p != null && Perception.isValidTarget(p)) {
                return p;
            }
        }
        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && !(target instanceof Player)) {
            return target;
        }
        return null;
    }

    public SuspicionTracker awareness() {
        return awareness;
    }

    public AwarenessState state() {
        int i = this.entityData.get(DATA_STATE);
        AwarenessState[] values = AwarenessState.values();
        return values[Math.max(0, Math.min(values.length - 1, i))];
    }

    public VoiceController voice() {
        return voice;
    }

    public GunHandler gun() {
        return gun;
    }

    public int variant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(int v) {
        this.entityData.set(DATA_VARIANT, Math.floorMod(v, VARIANTS));
    }

    @Nullable
    public BlockPos home() {
        return home;
    }

    public void setHome(BlockPos pos) {
        this.home = pos;
    }

    /** Solo para pruebas: deja de moverse y de girar la cabeza, pero sigue viendo y oyendo. */
    public void setFrozenForTest(boolean frozen) {
        this.frozenForTest = frozen;
    }

    public boolean isFrozenForTest() {
        return frozenForTest;
    }
}
