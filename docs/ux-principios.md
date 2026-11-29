# Principios de UX para Consolize

Guía para decidir el diseño. Cada principio dice de dónde viene, qué significa aquí y qué ya cumple o falta. Si una
decisión nueva choca con un principio, se revisa antes de hacerla.

## 1. El estado se ve, no se lee

**Fuente:** "Visibilidad del estado del sistema" y "Diseño estético y minimalista" de las 10 heurísticas de Nielsen
(nngroup.com/articles/ten-usability-heuristics).

**Aquí:** lo que está encendido se rellena, la batería es una pila, la memoria son ranuras del estante. El texto solo
cuando dice algo que el dibujo no puede ("Si abres otra, se cierra Firefox").

**Falta:** revisar Ajustes, que todavía explica casi todo con subtítulos.

## 2. Consistencia: el mismo botón hace lo mismo en todas partes

**Fuente:** heurística "Consistencia y estándares" (Nielsen) y la Ley de Jakob de Laws of UX (lawsofux.com): la gente
espera que algo funcione como lo que ya conoce.

**Aquí:** LB/RB cambian de sección en el dock, en el panel (pestañas) y en el selector (Abiertas / Todas). A elige,
B vuelve, X cierra, Y fija o quita. La barra de abajo está siempre en el mismo lugar con los mismos botones.

**Falta:** la pista de B en la barra de la app ("Mantén 2 s para…") se corta; revisar todas las pantallas con esta tabla.

## 3. Pocas opciones a la vez (Ley de Hick)

**Fuente:** Ley de Hick (lawsofux.com/hicks-law): cuantas más opciones, más se tarda en decidir.

**Aquí:** el panel se divide en pestañas en vez de una lista larga; el selector muestra hasta 5 favoritas y "Todas las
apps" aparte; los fondos son un solo fondo más "Se ve en" en vez de un ajuste por pantalla.

**Falta:** la revisión completa de Ajustes (qué sobra, qué se junta).

## 4. Mostrar primero lo esencial; lo avanzado, después

**Fuente:** "Divulgación progresiva" (nngroup.com/articles/progressive-disclosure).

**Aquí:** velo y desenfoque quedan bajo "Más"; la lista de todas las apps solo al pedirla.

**Falta:** aplicarlo en Ajustes → Panel de juego (hoy muestra todo de una vez y queda apretado).

## 5. Diseño para la tele y el control (la "experiencia a 3 metros")

**Fuente:** guías de diseño de Android TV (developer.android.com/design/ui/tv) y las Xbox Accessibility Guidelines
(learn.microsoft.com/gaming/accessibility).

**Aquí:** el foco siempre visible (aro o borde), objetivos grandes, nada que solo se pueda hacer con el dedo, la
cruceta llega a todo (incluidas las pestañas del panel), texto grande y con buen contraste sobre cualquier fondo.

**Falta:** revisar el contraste del texto sobre los GIF claros; que cada pantalla se pueda usar entera con el control.

## 6. Movimiento con propósito, corto y sin exagerar

**Fuente:** Material Design 3, duración y curvas (m3.material.io/styles/motion): lo pequeño se mueve en ~100–200 ms;
el movimiento acompaña un cambio, no decora.

**Aquí:** elegir una ficha sube y crece apenas en 160 ms sin rebote; el brillo de la ficha pasa una sola vez al entrar.

**Regla:** nada se repite en bucle salvo un estado activo (el punto de grabar).

## 7. Esperas que no se sientan como trabas

**Fuente:** "Skeleton screens" (nngroup.com/articles/skeleton-screens) y el Umbral de Doherty (lawsofux.com): responder
en menos de ~400 ms; si algo tarda, mostrar su forma enseguida.

**Aquí:** "Todas las apps" se abre al instante con un esqueleto y los íconos llegan después.

**Falta:** Juegos (la biblioteca ya tiene esqueleto) y cualquier lista que lea muchas apps.

## 8. Prevenir errores y dejar volver atrás

**Fuente:** heurísticas "Prevención de errores" y "Control y libertad del usuario" (Nielsen).

**Aquí:** cerrar una app pide X dos veces (con la tarjeta en rojo) y B cancela; el aviso de poca memoria dice qué se
perdería antes de que pase; "Orientación original" deshace la rotación.

## 9. Personalidad sin ruido

**Fuente:** el efecto estético-usabilidad (lawsofux.com/aesthetic-usability-effect): lo agradable se percibe más fácil
de usar; y la referencia de consolas con carácter (menú HOME de Wii U, ajustes rápidos de Switch y Steam Deck).

**Aquí:** íconos propios duotono, tu GIF en la cabecera del panel, el estante con cartuchos, sonidos propios.

**Regla:** un elemento con personalidad por pantalla como mucho; el resto, tranquilo.

## 10. Reconocer en vez de recordar

**Fuente:** heurística "Reconocer antes que recordar" (Nielsen).

**Aquí:** cada pantalla dice abajo qué hacen los botones; las apps se reconocen por su imagen y no solo por su nombre.

---

## Cómo usar esta guía

Antes de cambiar una pantalla, revisar:

1. ¿Lo que muestra se entiende sin leer subtítulos?
2. ¿Los botones hacen lo mismo que en el resto de la app?
3. ¿Hay más de 5–7 cosas a la vez? ¿Se pueden agrupar o esconder?
4. ¿Se puede usar entera con el control y se ve dónde está el foco?
5. ¿Las animaciones duran menos de 200 ms y no se repiten?
6. ¿Si algo tarda, se ve su forma enseguida?

Fuentes para profundizar: nngroup.com (artículos de Nielsen Norman Group), lawsofux.com, m3.material.io,
developer.android.com/design/ui/tv, learn.microsoft.com/gaming/accessibility, gameuidatabase.com (interfaces de juegos
y consolas para comparar).
