package com.saqueadores;

import com.saqueadores.awareness.AwarenessSettings;
import com.saqueadores.awareness.VisionSettings;
import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/** Configuración común (archivo config/saqueadores-common.toml). Valores por defecto del documento de diseño. */
public final class SaqueadoresConfig {
    public static final ForgeConfigSpec SPEC;
    public static final Common COMMON;
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        Pair<Common, ForgeConfigSpec> pair = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON = pair.getLeft();
        SPEC = pair.getRight();
        Pair<Client, ForgeConfigSpec> client = new ForgeConfigSpec.Builder().configure(Client::new);
        CLIENT = client.getLeft();
        CLIENT_SPEC = client.getRight();
    }

    /** Configuración de cada jugador (archivo config/saqueadores-client.toml). */
    public static final class Client {
        public final ForgeConfigSpec.BooleanValue showIndicators;
        public final ForgeConfigSpec.DoubleValue dyingSurroundVolume;

        Client(ForgeConfigSpec.Builder b) {
            showIndicators = b.comment("Mostrar los indicadores \"?\" y \"!\" arriba de los saqueadores")
                    .define("mostrarIndicadores", true);
            dyingSurroundVolume = b.comment("Volumen del resto de los sonidos mientras te estás muriendo (1 = no baja)")
                    .defineInRange("volumenAlrededorMuriendo", 0.3, 0.05, 1.0);
        }
    }

    private SaqueadoresConfig() {}

    public static final class Common {
        public final ForgeConfigSpec.DoubleValue suspicionThreshold;
        public final ForgeConfigSpec.DoubleValue alertThreshold;
        public final ForgeConfigSpec.DoubleValue decayPerSecond;
        public final ForgeConfigSpec.DoubleValue suspicionTimeoutSeconds;
        public final ForgeConfigSpec.DoubleValue searchSeconds;

        public final ForgeConfigSpec.DoubleValue coneDegrees;
        public final ForgeConfigSpec.DoubleValue dayRange;
        public final ForgeConfigSpec.DoubleValue darkRange;
        public final ForgeConfigSpec.DoubleValue crouchFactor;
        public final ForgeConfigSpec.DoubleValue sprintFactor;
        public final ForgeConfigSpec.DoubleValue baseGainPerSecond;
        public final ForgeConfigSpec.DoubleValue partialCoverFactor;

        public final ForgeConfigSpec.IntValue hearingGunshot;
        public final ForgeConfigSpec.IntValue hearingSuppressed;
        public final ForgeConfigSpec.IntValue hearingSteps;
        public final ForgeConfigSpec.IntValue hearingGlass;
        public final ForgeConfigSpec.IntValue perceptionRange;
        public final ForgeConfigSpec.IntValue perceptionInterval;

        public final ForgeConfigSpec.DoubleValue maxHealth;
        public final ForgeConfigSpec.IntValue reactionMinTicks;
        public final ForgeConfigSpec.IntValue reactionMaxTicks;
        public final ForgeConfigSpec.IntValue magazines;
        public final ForgeConfigSpec.DoubleValue dropGunChance;
        public final ForgeConfigSpec.DoubleValue backpackChance;
        public final ForgeConfigSpec.DoubleValue attachmentChance;
        public final ForgeConfigSpec.DoubleValue extraGunChance;
        public final ForgeConfigSpec.DoubleValue damageMultiplier;
        public final ForgeConfigSpec.DoubleValue headshotMultiplierMax;

        public final ForgeConfigSpec.IntValue campMinMembers;
        public final ForgeConfigSpec.IntValue campMaxMembers;
        public final ForgeConfigSpec.IntValue campRespawnDays;
        public final ForgeConfigSpec.IntValue campRespawnPlayerDistance;
        public final ForgeConfigSpec.IntValue campRadius;

        public final ForgeConfigSpec.BooleanValue patrolsEnabled;
        public final ForgeConfigSpec.IntValue patrolMinDistance;
        public final ForgeConfigSpec.IntValue patrolMaxDistance;
        public final ForgeConfigSpec.IntValue playersPerPatrol;
        public final ForgeConfigSpec.IntValue maxPatrols;
        public final ForgeConfigSpec.IntValue patrolMinSize;
        public final ForgeConfigSpec.IntValue patrolMaxSize;
        public final ForgeConfigSpec.IntValue routeMin;
        public final ForgeConfigSpec.IntValue routeMax;
        public final ForgeConfigSpec.IntValue patrolDespawnMinutes;
        public final ForgeConfigSpec.IntValue contactRange;
        public final ForgeConfigSpec.IntValue patrolSpawnSeconds;
        public final ForgeConfigSpec.IntValue allyAlertRadius;

        public final ForgeConfigSpec.BooleanValue playerSoundsEnabled;
        public final ForgeConfigSpec.IntValue playerSoundRange;
        public final ForgeConfigSpec.IntValue lowHealthPercent;
        public final ForgeConfigSpec.IntValue lowHealthMinSeconds;
        public final ForgeConfigSpec.IntValue lowHealthMaxSeconds;
        public final ForgeConfigSpec.BooleanValue raidersHearInjured;
        public final ForgeConfigSpec.IntValue raidersHearInjuredRange;

        public final ForgeConfigSpec.IntValue indicatorRange;
        public final ForgeConfigSpec.DoubleValue indicatorAlertSeconds;

        public final ForgeConfigSpec.IntValue weightPistola;
        public final ForgeConfigSpec.IntValue weightSubfusil;
        public final ForgeConfigSpec.IntValue weightEscopeta;
        public final ForgeConfigSpec.IntValue weightRifle;
        public final ForgeConfigSpec.IntValue weightMelee;
        public final ForgeConfigSpec.DoubleValue meleeDamageMultiplier;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> cuerpoACuerpo;

        public final ForgeConfigSpec.ConfigValue<List<? extends String>> pistolas;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> subfusiles;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> escopetas;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> rifles;

        Common(ForgeConfigSpec.Builder b) {
            b.comment("Sospecha y estados (tranquilo, sospecha, alerta)").push("sospecha");
            suspicionThreshold = b.comment("Sospecha a partir de la cual pasa a SOSPECHA").defineInRange("umbralSospecha", 30.0, 1.0, 99.0);
            alertThreshold = b.comment("Sospecha a la que pasa a ALERTA").defineInRange("umbralAlerta", 100.0, 2.0, 1000.0);
            decayPerSecond = b.comment("Cuánto baja la sospecha por segundo sin ver nada").defineInRange("bajaPorSegundo", 8.0, 0.0, 100.0);
            suspicionTimeoutSeconds = b.comment("Segundos en SOSPECHA sin novedades antes de volver a TRANQUILO").defineInRange("segundosSospecha", 25.0, 1.0, 600.0);
            searchSeconds = b.comment("Segundos buscando en ALERTA sin ver al jugador").defineInRange("segundosBusqueda", 45.0, 1.0, 600.0);
            b.pop();

            b.comment("Vista").push("vista");
            coneDegrees = b.comment("Ancho del cono de visión en grados").defineInRange("conoGrados", 110.0, 10.0, 360.0);
            dayRange = b.comment("Distancia máxima de vista de día (luz 15)").defineInRange("alcanceDia", 48.0, 1.0, 256.0);
            darkRange = b.comment("Distancia máxima de vista en oscuridad total (luz 0)").defineInRange("alcanceOscuridad", 12.0, 1.0, 256.0);
            crouchFactor = b.comment("Multiplicador si el jugador está agachado").defineInRange("factorAgachado", 0.5, 0.0, 10.0);
            sprintFactor = b.comment("Multiplicador si el jugador corre").defineInRange("factorCorriendo", 2.0, 0.0, 10.0);
            baseGainPerSecond = b.comment("Sospecha por segundo con el jugador pegado y de frente").defineInRange("gananciaBase", 60.0, 0.0, 1000.0);
            partialCoverFactor = b.comment("Multiplicador si se lo ve a través de vidrio u hojas").defineInRange("factorCoberturaParcial", 0.5, 0.0, 1.0);
            b.pop();

            b.comment("Oído y percepción").push("oido");
            hearingGunshot = b.comment("Distancia a la que se oye un disparo").defineInRange("disparo", 96, 0, 512);
            hearingSuppressed = b.comment("Distancia a la que se oye un disparo con silenciador").defineInRange("disparoSilenciado", 16, 0, 512);
            hearingSteps = b.comment("Distancia a la que se oyen pasos corriendo (agachado no se oye)").defineInRange("pasos", 8, 0, 64);
            hearingGlass = b.comment("Distancia a la que se oye un vidrio roto").defineInRange("vidrio", 16, 0, 128);
            perceptionRange = b.comment("Solo se revisan jugadores a menos de esta distancia").defineInRange("alcancePercepcion", 64, 8, 256);
            perceptionInterval = b.comment("Cada cuántos ticks se revisa vista y oído").defineInRange("intervaloTicks", 5, 1, 40);
            b.pop();

            b.comment("Campamentos (aparecen al generar terreno nuevo; su frecuencia está en los archivos de generación del mod)").push("campamentos");
            campMinMembers = b.comment("Saqueadores mínimos por campamento").defineInRange("miembrosMin", 3, 1, 12);
            campMaxMembers = b.comment("Saqueadores máximos por campamento").defineInRange("miembrosMax", 6, 1, 12);
            campRespawnDays = b.comment("Días de juego que tarda en volver la gente después de que muere el último").defineInRange("diasReaparicion", 14, 1, 365);
            campRespawnPlayerDistance = b.comment("No vuelve la gente si hay un jugador a menos de esta distancia").defineInRange("distanciaJugador", 64, 0, 256);
            campRadius = b.comment("Radio del campamento: dónde se buscan cofres y camas").defineInRange("radio", 16, 4, 48);
            b.pop();

            b.comment("Patrullas que aparecen solas en el Overworld").push("patrullas");
            patrolsEnabled = b.comment("Si aparecen patrullas solas").define("activadas", true);
            patrolMinDistance = b.comment("Distancia mínima a todo jugador para aparecer (además, fuera de su vista)").defineInRange("distanciaMin", 48, 16, 256);
            patrolMaxDistance = b.comment("Distancia máxima al jugador elegido para aparecer").defineInRange("distanciaMax", 96, 16, 256);
            playersPerPatrol = b.comment("Una patrulla cada tantos jugadores conectados").defineInRange("jugadoresPorPatrulla", 3, 1, 100);
            maxPatrols = b.comment("Tope de patrullas a la vez (0 = ninguna)").defineInRange("maxPatrullas", 6, 0, 100);
            patrolMinSize = b.comment("Integrantes mínimos").defineInRange("tamanoMin", 2, 1, 10);
            patrolMaxSize = b.comment("Integrantes máximos").defineInRange("tamanoMax", 4, 1, 10);
            routeMin = b.comment("El líder camina hasta un punto a por lo menos esta distancia").defineInRange("recorridoMin", 100, 8, 1000);
            routeMax = b.comment("... y a lo sumo esta").defineInRange("recorridoMax", 200, 8, 1000);
            patrolDespawnMinutes = b.comment("Minutos sin contacto con jugadores para desaparecer (si además están lejos)").defineInRange("minutosSinContacto", 10, 1, 600);
            contactRange = b.comment("Un jugador a menos de esta distancia cuenta como contacto (y como cerca)").defineInRange("distanciaContacto", 64, 8, 256);
            patrolSpawnSeconds = b.comment("Cada cuántos segundos se intenta hacer aparecer una patrulla").defineInRange("segundosEntreIntentos", 60, 5, 3600);
            allyAlertRadius = b.comment("Al pasar a ALERTA avisa a los saqueadores a esta distancia (0 = no avisa)").defineInRange("avisoGrupo", 32, 0, 128);
            b.pop();

            b.comment("Sonidos del jugador herido (parte rota, poca vida, curado); los audios van en el paquete de voces").push("jugador");
            playerSoundsEnabled = b.comment("Si suenan").define("activados", true);
            playerSoundRange = b.comment("Distancia a la que los oyen otros jugadores (el de poca vida se oye a 16 como cualquier sonido)").defineInRange("alcance", 16, 1, 128);
            lowHealthPercent = b.comment("Por debajo de este porcentaje de vida se queja / respira agitado").defineInRange("pocaVidaPorcentaje", 30, 1, 99);
            lowHealthMinSeconds = b.comment("Pausa mínima en segundos entre quejidos con poca vida (desde que termina el anterior)").defineInRange("pocaVidaSegundosMin", 10, 1, 600);
            lowHealthMaxSeconds = b.comment("Pausa máxima en segundos entre quejidos con poca vida").defineInRange("pocaVidaSegundosMax", 15, 1, 600);
            raidersHearInjured = b.comment("Si los saqueadores oyen los quejidos (pasan a SOSPECHA)").define("saqueadoresOyen", false);
            raidersHearInjuredRange = b.comment("Distancia a la que los saqueadores oyen los quejidos").defineInRange("saqueadoresOyenDistancia", 8, 1, 64);
            b.pop();

            b.comment("Indicadores \"?\" y \"!\" (cada jugador ve solo los suyos; no atraviesan paredes)").push("indicadores");
            indicatorRange = b.comment("Distancia hasta la que se ven los indicadores").defineInRange("distancia", 32, 0, 128);
            indicatorAlertSeconds = b.comment("Segundos que se ve el \"!\" al pasar a ALERTA").defineInRange("segundosAlerta", 3.0, 0.0, 30.0);
            b.pop();

            b.comment("Combate y armas").push("combate");
            maxHealth = b.comment("Vida máxima").defineInRange("vida", 24.0, 1.0, 1000.0);
            reactionMinTicks = b.comment("Ticks mínimos desde que te ve hasta el primer disparo").defineInRange("reaccionMin", 10, 0, 200);
            reactionMaxTicks = b.comment("Ticks máximos desde que te ve hasta el primer disparo").defineInRange("reaccionMax", 20, 0, 200);
            magazines = b.comment("Cargadores de repuesto con los que aparece").defineInRange("cargadores", 3, 0, 50);
            dropGunChance = b.comment("Probabilidad de soltar el arma al morir (con poca munición)").defineInRange("probSoltarArma", 0.25, 0.0, 1.0);
            backpackChance = b.comment("Probabilidad de aparecer con mochila de Sophisticated Backpacks (si está instalado)").defineInRange("probMochila", 0.7, 0.0, 1.0);
            attachmentChance = b.comment("Probabilidad de que la mochila tenga un accesorio de arma").defineInRange("probAccesorio", 0.10, 0.0, 1.0);
            extraGunChance = b.comment("Probabilidad de que la mochila tenga un arma extra (descargada)").defineInRange("probArmaExtra", 0.04, 0.0, 1.0);
            damageMultiplier = b.comment("Multiplicador del daño de los tiros de los saqueadores (1 = igual que un jugador)").defineInRange("danoSaqueadores", 0.5, 0.0, 10.0);
            headshotMultiplierMax = b.comment("Tope del multiplicador de tiro a la cabeza de los saqueadores").defineInRange("multiplicadorCabezaMax", 1.5, 1.0, 10.0);
            weightMelee = b.comment("Probabilidad relativa de cada tipo de arma al aparecer (se suman y se reparte)").defineInRange("pesoCuerpoACuerpo", 40, 0, 1000);
            weightEscopeta = b.defineInRange("pesoEscopeta", 25, 0, 1000);
            weightPistola = b.defineInRange("pesoPistola", 20, 0, 1000);
            weightSubfusil = b.defineInRange("pesoSubfusil", 10, 0, 1000);
            weightRifle = b.defineInRange("pesoRifle", 5, 0, 1000);
            meleeDamageMultiplier = b.comment("Multiplicador del daño cuerpo a cuerpo de los saqueadores (1 = como un jugador con esa arma)").defineInRange("danoCuerpoACuerpo", 0.75, 0.0, 10.0);
            cuerpoACuerpo = b.comment("Armas cuerpo a cuerpo: ids de items, o armas de LR Tactical (lrtactical:dagger, lrtactical:karambit, lrtactical:baseball_bat). Las que no existan se saltean.")
                    .defineListAllowEmpty("cuerpoACuerpo", List.of("lrtactical:dagger", "lrtactical:karambit", "lrtactical:baseball_bat",
                            "farmersdelight:iron_knife", "farmersdelight:flint_knife", "minecraft:stone_axe", "minecraft:iron_axe"), SaqueadoresConfig::isId);
            pistolas = b.comment("Armas de TACZ por tipo (identificadores del pack)").defineListAllowEmpty("pistolas", List.of("tacz:glock_17", "tacz:m1911"), SaqueadoresConfig::isId);
            subfusiles = b.defineListAllowEmpty("subfusiles", List.of("tacz:ump45", "tacz:uzi"), SaqueadoresConfig::isId);
            escopetas = b.defineListAllowEmpty("escopetas", List.of("tacz:m870", "tacz:db_short"), SaqueadoresConfig::isId);
            rifles = b.defineListAllowEmpty("rifles", List.of("tacz:ak47", "tacz:m4a1"), SaqueadoresConfig::isId);
            b.pop();
        }

        public AwarenessSettings awareness() {
            return new AwarenessSettings(suspicionThreshold.get(), alertThreshold.get(), decayPerSecond.get(),
                    suspicionTimeoutSeconds.get(), searchSeconds.get());
        }

        public VisionSettings vision() {
            return new VisionSettings(coneDegrees.get(), dayRange.get(), darkRange.get(), crouchFactor.get(),
                    sprintFactor.get(), baseGainPerSecond.get(), partialCoverFactor.get());
        }
    }

    private static boolean isId(Object o) {
        return o instanceof String s && s.contains(":");
    }
}
