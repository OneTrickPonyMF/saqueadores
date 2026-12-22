package com.saqueadores.player;

/**
 * Cuándo arrancar el quejido de poca vida en el cliente: nunca mientras suena el anterior (sirve igual para audios de
 * 2 segundos o de un minuto); al terminar, una pausa; la primera vez, una espera corta.
 */
public final class BreathingLoop {
    private final int initialDelay;
    private boolean low;
    private boolean playing;
    private int pause;

    public BreathingLoop(int initialDelayTicks) {
        this.initialDelay = initialDelayTicks;
    }

    public void setLow(boolean isLow) {
        if (isLow && !low) {
            pause = initialDelay;
            playing = false;
        }
        low = isLow;
    }

    /**
     * Sonó el alivio de curado: el audio actual se corta (eso lo hace quien lo reproduce) y el siguiente espera la
     * pausa entera, como si el anterior acabara de terminar.
     */
    public void interrupt() {
        if (low) {
            playing = true;
        }
    }

    public boolean isLow() {
        return low;
    }

    /**
     * Un tick del cliente.
     *
     * @param soundActive si el último audio sigue sonando
     * @param randomUnit  número al azar en [0, 1) para la pausa
     * @return true si hay que arrancar un audio ahora
     */
    public boolean tick(boolean soundActive, int minPause, int maxPause, double randomUnit) {
        if (!low) {
            return false;
        }
        if (soundActive) {
            playing = true;
            return false;
        }
        if (playing) {
            playing = false;
            pause = minPause + (int) ((Math.max(minPause, maxPause) - minPause) * randomUnit);
        }
        if (pause > 0) {
            pause--;
            return false;
        }
        playing = true;
        return true;
    }
}
