package ichttt.mods.firstaid.api.damagesystem;

/** Esqueleto para compilar: la clase real la trae First Aid (ichttt). */
public abstract class AbstractDamageablePart {
    public final boolean canCauseDeath;
    public AbstractPartHealer activeHealer;
    public float currentHealth;

    protected AbstractDamageablePart(boolean canCauseDeath) {
        this.canCauseDeath = canCauseDeath;
    }

    public abstract int getMaxHealth();
}
