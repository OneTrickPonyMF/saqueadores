package ichttt.mods.firstaid.api.damagesystem;

/** Esqueleto para compilar: la clase real la trae First Aid (ichttt). */
public abstract class AbstractPlayerDamageModel implements Iterable<AbstractDamageablePart> {
    public abstract int getMorphineTicks();

    public abstract void scheduleResync();
}
