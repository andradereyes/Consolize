"""
Juegos de sonidos de navegación de Consolize (moverse, elegir, volver, cambiar de sección, abrir el panel, salir).
Sintetizados desde cero (sin muestras de otras consolas). Uso:  python make_nav_sounds.py <carpeta res/raw>
Cada juego deja nav_<juego>_<sonido>.wav (mono, 44,1 kHz, 16 bits). "clasico" son los de siempre (nav_<sonido>.wav).
"""
import math, random, struct, sys, wave, os

SR = 44100

def env(n, attack=0.002, decay=0.06, curve=1.0):
    """Ataque corto (sin clic) y caída exponencial; los últimos 5 ms se apagan del todo."""
    a = max(1, int(attack * SR)); out = []
    for i in range(n):
        t = i / SR
        e = (i / a) if i < a else math.exp(-(t - attack) / decay) ** curve
        tail = min(1.0, (n - i) / (0.005 * SR))
        out.append(e * tail)
    return out

def tone(dur, freqs, decay, partials=((1, 1.0),), glide=0.0, wave_fn=math.sin, attack=0.002, vib=0.0):
    """Notas (una o varias seguidas en [freqs] como (inicio_s, hz)), con parciales y deslizamiento de tono."""
    n = int(dur * SR); buf = [0.0] * n
    for start, f in freqs:
        s0 = int(start * SR); m = n - s0
        e = env(m, attack, decay)
        ph = [0.0] * len(partials)
        for i in range(m):
            t = i / SR
            ff = f * (1 + glide * min(1.0, t / 0.06)) * (1 + vib * math.sin(2 * math.pi * 6 * t))
            v = 0.0
            for k, (mult, amp) in enumerate(partials):
                ph[k] += 2 * math.pi * ff * mult / SR
                v += amp * wave_fn(ph[k])
            buf[s0 + i] += v * e[i]
    return buf

def noise_tick(dur, decay, cutoff=0.25, seed=1):
    random.seed(seed); n = int(dur * SR); e = env(n, 0.0005, decay); y = 0.0; out = []
    for i in range(n):
        y += cutoff * (random.uniform(-1, 1) - y)   # paso bajo simple: más suave que el ruido blanco
        out.append(y * e[i] * 3)
    return out

def fade(buf, ms=60):
    """Apaga los últimos [ms] con una curva suave (sin corte al final)."""
    n = len(buf); f = min(n, int(ms / 1000 * SR))
    for i in range(f):
        k = 1 - i / f
        buf[n - f + i] *= k * k
    return buf

def mix(*bufs):
    n = max(len(b) for b in bufs); out = [0.0] * n
    for b in bufs:
        for i, v in enumerate(b): out[i] += v
    return out

def soft_square(ph):   # cuadrada redondeada (sin el zumbido áspero de la cuadrada pura)
    return math.tanh(3 * math.sin(ph))

def save(path, buf, peak_db=-7.0):
    m = max(1e-9, max(abs(v) for v in buf)); g = 10 ** (peak_db / 20) / m
    with wave.open(path, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b''.join(struct.pack('<h', int(max(-1, min(1, v * g)) * 32767)) for v in buf))

# Cada juego: (sonido -> buffer). Los de mover son los más cortos y bajos (se oyen mucho).
def packs():
    P = {}
    # Burbuja: gotas redondas que suben un poco de tono.
    bub = ((1, 1.0), (2, 0.15))
    P['burbuja'] = {
        'move':   (tone(0.06, [(0, 880)], 0.018, bub, glide=0.25), -13),
        # Una sola burbuja que sube (las dos notas sonaban a campanilla; Diego prefirió algo más redondo).
        'select': (tone(0.14, [(0, 587)], 0.045, ((1, 1.0), (2, 0.08)), glide=0.6), -8),
        'back':   (tone(0.15, [(0, 880), (0.05, 587)], 0.04, bub, glide=-0.15), -9),
        'tab':    (tone(0.09, [(0, 740)], 0.03, bub, glide=0.35), -10),
        'open':   (tone(0.24, [(0, 523), (0.06, 784), (0.12, 1046)], 0.05, bub, glide=0.15), -8),
        'exit':   (tone(0.3, [(0, 1046), (0.08, 784), (0.16, 523)], 0.06, bub, glide=-0.1), -8),
    }
    # Madera: marimba cálida (fundamental y el parcial 4x que se apaga rápido).
    mar = ((1, 1.0), (4, 0.25), (10, 0.05))
    P['madera'] = {
        # Más largos que su caída (antes se cortaban con la nota todavía sonando) y con una cola suave al final.
        'move':   (fade(tone(0.16, [(0, 523)], 0.025, mar)), -11),
        'select': (fade(tone(0.42, [(0, 392), (0.06, 587)], 0.06, mar)), -7),
        'back':   (fade(tone(0.4, [(0, 587), (0.06, 392)], 0.055, mar)), -8),
        'tab':    (fade(tone(0.26, [(0, 440)], 0.04, mar)), -9),
        # Abrir el panel: dos notas suaves que suben (antes tres rápidas, sonaba raro).
        'open':   (fade(tone(0.6, [(0, 523), (0.09, 784)], 0.09, mar, attack=0.004)), -8),
        'exit':   (fade(tone(0.62, [(0, 659), (0.08, 494), (0.16, 330)], 0.08, mar)), -7),
    }
    # Suave: al estilo de las interfaces de consola de hoy (tranquilas, casi sin tono): senos puros con ataque blando,
    # muy cortos y bajos de volumen; moverse es un "toc" apagado, cambiar de sección un soplo de aire. Hechos desde cero.
    pure = ((1, 1.0), (2, 0.06))
    def airy(dur, decay, seed):
        return noise_tick(dur, decay, cutoff=0.06, seed=seed)
    P['suave'] = {
        'move':   (fade(mix(tone(0.07, [(0, 620)], 0.012, pure, attack=0.003), [v * 0.25 for v in airy(0.07, 0.008, 3)]), 30), -17),
        'select': (fade(tone(0.2, [(0, 698)], 0.045, pure, glide=0.08, attack=0.004), 80), -12),
        'back':   (fade(tone(0.2, [(0, 587)], 0.045, pure, glide=-0.1, attack=0.004), 80), -13),
        'tab':    (fade(mix([v * 0.6 for v in airy(0.16, 0.05, 7)], tone(0.16, [(0, 466)], 0.035, pure, attack=0.006)), 70), -15),
        'open':   (fade(tone(0.42, [(0, 587), (0.07, 880)], 0.09, pure, attack=0.012), 140), -12),
        'exit':   (fade(tone(0.42, [(0, 880), (0.07, 587)], 0.09, pure, attack=0.012), 140), -12),
    }
    # Aire: clics cortos y cristalinos con un poco de sala (estilo de las interfaces de PC para la tele, tipo Big Picture).
    glass = ((1, 1.0), (2.01, 0.35), (3.02, 0.12))
    P['aire'] = {
        'move':   (room(fade(mix(band_noise(0.03, 3200, 0.006, 11), tone(0.03, [(0, 2350)], 0.006, ((1, 1.0),), attack=0.0008)), 15), 0.12), -18),
        'select': (room(fade(tone(0.16, [(0, 1318), (0.035, 1976)], 0.03, glass, attack=0.001), 60), 0.22), -13),
        'back':   (room(fade(tone(0.16, [(0, 1480), (0.035, 988)], 0.03, glass, attack=0.001), 60), 0.22), -14),
        'tab':    (room(fade(mix(sweep_noise(0.14, 900, 4200, 0.05, 5), tone(0.14, [(0.02, 1760)], 0.02, glass, attack=0.002)), 50), 0.18), -16),
        'open':   (room(fade(tone(0.5, [(0, 1175), (0.06, 1568), (0.12, 2349)], 0.08, glass, attack=0.003), 160), 0.3), -13),
        'exit':   (room(fade(tone(0.5, [(0, 2349), (0.06, 1568), (0.12, 1175)], 0.08, glass, attack=0.003), 160), 0.3), -13),
    }
    # Pop: golpecitos graves y redondos que bajan de tono, sin brillo (estilo de los menús de consola de sala, tipo Xbox).
    pop = ((1, 1.0), (2, 0.18))
    P['pop'] = {
        'move':   (fade(tone(0.05, [(0, 330)], 0.012, pop, glide=-0.35, attack=0.0015), 20), -14),
        'select': (fade(mix(tone(0.14, [(0, 523)], 0.035, pop, glide=-0.3, attack=0.002), tone(0.14, [(0.03, 784)], 0.03, pop, glide=-0.2, attack=0.002)), 60), -10),
        'back':   (fade(tone(0.14, [(0, 440)], 0.035, pop, glide=-0.45, attack=0.002), 60), -11),
        'tab':    (fade(mix(tone(0.1, [(0, 392)], 0.02, pop, glide=-0.3, attack=0.0015), tone(0.1, [(0.045, 392)], 0.02, pop, glide=-0.3, attack=0.0015)), 40), -13),
        'open':   (fade(tone(0.38, [(0, 392), (0.07, 523), (0.14, 659)], 0.06, pop, glide=-0.1, attack=0.004), 120), -10),
        'exit':   (fade(tone(0.38, [(0, 659), (0.07, 523), (0.14, 392)], 0.06, pop, glide=-0.15, attack=0.004), 120), -10),
    }
    return P

def band_noise(dur, center, decay, seed):
    """Ruido filtrado alrededor de [center] Hz (dos polos): un clic con color, no un siseo."""
    random.seed(seed); n = int(dur * SR); e = env(n, 0.0005, decay)
    r = 0.97; w = 2 * math.pi * center / SR; a1 = -2 * r * math.cos(w); a2 = r * r
    y1 = y2 = 0.0; out = []
    for i in range(n):
        x = random.uniform(-1, 1)
        y = x - a1 * y1 - a2 * y2
        y2, y1 = y1, y
        out.append(y * e[i] * 0.08)
    return out

def sweep_noise(dur, f0, f1, decay, seed):
    """Soplo de aire que sube de [f0] a [f1] Hz (cambiar de sección)."""
    random.seed(seed); n = int(dur * SR); e = env(n, 0.01, decay); y1 = y2 = 0.0; out = []
    for i in range(n):
        f = f0 + (f1 - f0) * i / n
        r = 0.95; w = 2 * math.pi * f / SR; a1 = -2 * r * math.cos(w); a2 = r * r
        y = random.uniform(-1, 1) - a1 * y1 - a2 * y2
        y2, y1 = y1, y
        out.append(y * e[i] * 0.1)
    return out

def room(buf, amount):
    """Un poco de sala: ecos cortos que se apagan (tres retardos), con cola extra al final."""
    tail = int(0.12 * SR); out = buf + [0.0] * tail
    for ms, g in ((23, 0.5), (37, 0.35), (53, 0.25)):
        d = int(ms / 1000 * SR)
        for i in range(d, len(out)):
            out[i] += out[i - d] * g * amount
    return fade(out, 90)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else '.'
    only = sys.argv[2] if len(sys.argv) > 2 else None   # un solo juego (p. ej. madera)
    for pack, sounds in packs().items():
        if only and pack != only: continue
        for kind, (buf, db) in sounds.items():
            save(os.path.join(out, f'nav_{pack}_{kind}.wav'), buf, db)
    print('listo')
