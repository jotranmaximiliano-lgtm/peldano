# Evidencia para los entrenamientos de Peldaño

Estudios y guías para decidir qué entrenamientos arma la app, qué dice cada uno y qué cambiaría.
Búsqueda hecha en PubMed el 30-dic-2026.

**Cómo leerlo**

- **Confianza** es una valoración nuestra: *alta* (guía oficial o muchos ensayos que coinciden),
  *media* (metaanálisis con reservas o ensayos medianos), *baja* (pocos participantes, estudio
  observacional u opinión de expertos).
- De casi todos se leyó el **resumen original**. Del ACSM 2026, la OMS 2020, Craven y Frandsen se
  consultaron además partes del **texto completo** (marcados con †).
- No es una revisión sistemática: se buscó por tema y se dio prioridad a guías y metaanálisis.
- «En la app» describe el código de `entrenamiento.html` antes de los cambios de esa fecha.

## Qué cambiar primero

**Aplicados el 30-dic-2026: los números 1 a 4.** La columna «Qué pasa hoy» cuenta cómo estaba antes.
El 5 al 8 siguen pendientes.

| # | Qué pasa hoy en la app | Qué dice la evidencia | Cambio propuesto |
|---|---|---|---|
| 1 | El aviso «sube un poco el peso» solo sale si **no** hay 1RM guardado. Con 1RM, los kilos salen de la mejor marca, y esa marca solo se actualiza con series al fallo, que el plan evita. La carga puede quedarse fija. | Hay que progresar; sirve subir peso o repeticiones [1, 5, 6] | Aplicar el aviso siempre: al llegar al tope de repeticiones con el margen pedido, subir 2–10 % |
| 2 | La salida larga dura lo mismo desde el primer día: los minutos que elegiste. | Más lesiones cuando una salida supera en más de 10 % a la más larga de los últimos 30 días [18] | Calcular la salida larga desde tu máximo de 30 días, con tope de +10 % |
| 3 | Las suspensiones de dedos salen desde nivel intermedio, y ese nivel mide experiencia **entrenando**, no escalando. | Los ensayos se hicieron con escaladores experimentados o avanzados [20–23] | Preguntar aparte cuánto llevas escalando; suspensiones desde 2 años (el corte es convención de la app) |
| 4 | La Guía dice que no mezclar abdominales con pierna «reduce el riesgo de lesión», y pide 20 min de enfriamiento. | No encontramos estudios que apoyen lo primero. El enfriamiento activo casi no ayuda a recuperarse [29] | Quitar esa frase y dejar el enfriamiento como opcional y corto |
| 5 | La edad no cambia el plan. | Desde 65 años: equilibrio y fuerza funcional 3 o más días por semana [2, 32] | Añadir un bloque corto de equilibrio desde los 65 |
| 6 | Un padecimiento en Perfil solo muestra una nota. No se pregunta por síntomas ni embarazo. | El riesgo depende de actividad actual, síntomas o enfermedad, e intensidad deseada [3] | Tres preguntas antes del primer plan; sin nada intenso si alguna sale positiva |
| 7 | Con meta de correr, la fuerza va al 75–85 % del 1RM. | Mejoran el rendimiento las cargas de 80 % o más; con 40–79 % no se vio mejora en la economía de carrera [16, 17] | Subir a 80–87 % para intermedios y avanzados |
| 8 | En 30 min, la fuerza solo cabe quitando series. | Alternar ejercicios opuestos ahorra tiempo con resultados parecidos [8] | Emparejar empuje con jalón en sesiones de 30 y 45 min |

## Lo que la app ya hace bien

- Cada grupo grande dos veces por semana, ~80 % para fuerza, 2–3 series y ~10 series semanales para
  músculo [1].
- El ciclo de 3 semanas como opción y no como obligación: la periodización no cambió los resultados
  de forma consistente [1].
- Fuerza lejos del fallo y músculo más cerca [7].
- Cardio casi todo suave con una sesión intensa [13, 14].
- Víspera de guardia sin llegar al fallo [26] y sesión más ligera si dormiste poco [25].
- Circuito en base a esfuerzo medio [11, 12].

## 1. Guías generales y seguridad

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 1 | [ACSM, 2026 †](https://pubmed.ncbi.nlm.nih.gov/41843416/) · 137 revisiones, más de 30 000 personas | Fuerza: 80 % o más, 2–3 series, recorrido completo, 2 o más días. Músculo: 10 o más series semanales. Potencia: 30–70 % y rápido. No hace falta llegar al fallo; bastan 2–3 repeticiones de reserva. Ligas y entrenar en casa también funcionan. | Alta | Base de todas las sesiones de fuerza |
| 2 | [OMS, 2020 †](https://pubmed.ncbi.nlm.nih.gov/33239350/) | 150–300 min moderados o 75–150 vigorosos, y fuerza 2 o más días. Mayores: equilibrio y fuerza 3 o más días. Embarazo sin contraindicaciones: actividad regular, sin ejercicios boca arriba después del primer trimestre. | Alta | Metas de salud, mayores y embarazo |
| 3 | [ACSM, revisión previa al ejercicio, 2015](https://pubmed.ncbi.nlm.nih.gov/26473759/) | Se decide con tres datos: actividad actual, síntomas o enfermedad cardiovascular, metabólica o renal, e intensidad deseada. | Alta (consenso) | Preguntas antes del primer plan |

## 2. Fuerza y músculo

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 4 | [Pelland, 2026](https://pubmed.ncbi.nlm.nih.gov/41343037/) · 67 estudios, 2 058 personas | Más series dan más músculo y fuerza, cada vez con menos ganancia, sobre todo en fuerza. Más días ayudan a la fuerza; en músculo casi no. Contar media serie para los músculos que solo ayudan describe mejor los datos. | Media-alta | Contar el remo como media serie de bíceps |
| 5 | [ACSM, 2009](https://pubmed.ncbi.nlm.nih.gov/19204579/) | Subir 2–10 % cuando haces 1 o 2 repeticiones más de las pedidas. La edición de 2026 la actualiza y mantiene la progresión, sin repetir esta cifra en lo que leímos. | Media | Regla para subir peso |
| 6 | [Plotkin, 2022](https://pubmed.ncbi.nlm.nih.gov/36199287/) · 43 personas, 8 semanas | Subir peso o subir repeticiones dio resultados parecidos. | Media | En casa se puede progresar sin más peso |
| 7 | [Robinson, 2024](https://pubmed.ncbi.nlm.nih.gov/38970765/) | Cerca del fallo crece más el músculo; en fuerza casi no importa. Los autores lo llaman exploratorio. | Media | Mantener el margen actual por meta |
| 8 | [Zhang, 2025](https://pubmed.ncbi.nlm.nih.gov/39903375/) · 19 estudios, 313 personas | Las superseries acortan la sesión con ganancias parecidas, pero se sienten más duras. Conviene emparejar músculos opuestos. | Media | Sesiones de 30 y 45 min; no en víspera |
| 9 | [Iversen, 2021](https://pubmed.ncbi.nlm.nih.gov/34125411/) | Con poco tiempo: un ejercicio de pierna, uno de jalón y uno de empuje, y mínimo 4 series semanales por músculo. Calentar con el propio ejercicio. | Media (revisión narrativa) | Versión mínima cuando no alcanza el tiempo |
| 10 | [Kikuchi, 2017](https://pubmed.ncbi.nlm.nih.gov/29541130/) · 18 hombres, 8 semanas | Flexiones y press de banca con carga equivalente (40 % del 1RM) dieron ganancias parecidas. | Baja | Apoya el plan «solo mi cuerpo» |

Sobre el margen de repeticiones: la gente se queda corta por cerca de una al calcular cuántas le
faltan para el fallo, y acierta más en series de 12 o menos
([Halperin, 2022](https://pubmed.ncbi.nlm.nih.gov/34542869/)).

## 3. Trabajo de bombero

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 11 | [Mason, 2023](https://pubmed.ncbi.nlm.nih.gov/36727716/) · 7 bomberos | A los 10 min de una sesión intensa tardaron 430 s en la prueba de incendio, contra 297 s descansados. A los 60 min la diferencia ya no era significativa, pero el 43 % seguía más lento. | Baja (muy pocos) | En turno, nada intenso |
| 12 | [Dennison, 2012](https://pubmed.ncbi.nlm.nih.gov/22446677/) · 49 bomberos | Entrenar justo antes los hizo 9.6 % más lentos, y aun así superaron a cerca del 70 % de los no entrenados. | Baja-media | Conviene entrenar en turno, con medida |

- **Qué capacidades importan.** La condición cardiorrespiratoria fue la más ligada al desempeño, y
  después el agarre ([Ras, 2022](https://pubmed.ncbi.nlm.nih.gov/36231242/)). En circuitos de tareas
  destacaron la capacidad y la potencia anaeróbicas, y después la fuerza de pierna
  ([Martin, 2026](https://pubmed.ncbi.nlm.nih.gov/41670622/)). Son correlaciones, no prueba de causa.
- **Una referencia de resistencia.** En el Reino Unido se calculó un mínimo de 42.3 ml/kg/min de
  VO2máx ([Siddall, 2016](https://pubmed.ncbi.nlm.nih.gov/26853098/)). Sirve como referencia junto al
  test de Cooper, no como apto o no apto.
- **El ejercicio funciona en bomberos.** Mejoró grasa corporal, capacidad aeróbica, resistencia y
  fuerza en 9 ensayos con 462 personas ([Andrews, 2019](https://pubmed.ncbi.nlm.nih.gov/30779389/)).
- **Circuito con equipo de bombero.** Dos días por semana, 1 hora, 12 semanas: el 100 % completó la
  prueba de incendio, contra 56 % del grupo de control; 20 bomberos
  ([Pawlak, 2015](https://pubmed.ncbi.nlm.nih.gov/25162645/)).
- **El circuito solo no alcanza.** Quedó por debajo del pulso medido al apagar un incendio; los autores piden
  sumar cardio intenso y fuerza pesada ([Abel, 2011](https://pubmed.ncbi.nlm.nih.gov/21873900/)).
- **Corazón.** El 45 % de las muertes en servicio en Estados Unidos fue por enfermedad cardiaca, y el
  12.5 % de las coronarias ocurrió durante entrenamiento físico
  ([Kales, 2007](https://pubmed.ncbi.nlm.nih.gov/17377158/)). Refuerza las preguntas de seguridad.

## 4. Correr, rodar y combinar con fuerza

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 13 | [Seiler, 2010](https://pubmed.ncbi.nlm.nih.gov/20861519/) | Los atletas de resistencia hacen cerca del 80 % de sus sesiones suaves y 20 % intensas. Entrenan 10 o más veces por semana. | Media (descriptivo, élite) | Mayoría suave |
| 14 | [Rosenblat, 2025](https://pubmed.ncbi.nlm.nih.gov/39888556/) · 13 estudios, 348 atletas | Sin diferencia general entre repartos. Los recreativos podrían mejorar más con algo de intensidad media. | Media | No imponer un 80/20 estricto |
| 15 | [Cochrane, 2026](https://pubmed.ncbi.nlm.nih.gov/41810896/) · 58 ensayos, 2 075 personas | Los intervalos suben el VO2máx apenas más que el cardio continuo (1.39 ml/kg/min) y no reducen más la cintura. Ningún estudio informó efectos adversos. | Baja-moderada, según los autores | Intervalos como opción, no obligación |
| 16 | [Llanos-Lagos, 2024, rendimiento](https://pubmed.ncbi.nlm.nih.gov/38627351/) | La fuerza con 80 % o más mejora el rendimiento al correr; combinar métodos, más. | Muy baja a moderada, según los autores | Fuerza pesada para corredores |
| 17 | [Llanos-Lagos, 2024, economía](https://pubmed.ncbi.nlm.nih.gov/38165636/) | Con 40–79 % no mejoró la economía. Los saltos ayudaron a 12 km/h o menos. | Moderada para carga alta y saltos | Saltos sencillos para ritmos lentos |
| 18 | [Frandsen, 2025 †](https://pubmed.ncbi.nlm.nih.gov/40623829/) · 5 205 corredores | Superar en más de 10 % la salida más larga de 30 días se asoció con 52–128 % más lesiones, según el salto. El cambio de una semana a otra no mostró relación. | Media (observacional) | Tope de la salida larga |

- **La regla del 10 % semanal no protegió** a 532 principiantes: 20.8 % de lesionados contra 20.3 %
  ([Buist, 2008](https://pubmed.ncbi.nlm.nih.gov/17940147/)). El tope que conviene es por **salida**.
- **Intervalos de 4 × 4 min** al 90–95 % de la FC máxima, con 3 min suaves: VO2máx +7.2 % en 8
  semanas, en hombres ya entrenados ([Helgerud, 2007](https://pubmed.ncbi.nlm.nih.gov/17414804/)).
  Opción para avanzados; la app usa 3 min.
- **Fuerza y cardio se llevan bien.** En 43 estudios, combinarlos no frenó músculo ni fuerza máxima;
  sí la fuerza explosiva, sobre todo en la misma sesión
  ([Schumann, 2022](https://pubmed.ncbi.nlm.nih.gov/34757594/)). Otro análisis vio una pequeña
  interferencia en la fuerza de pierna de los hombres, no de las mujeres
  ([Huiberts, 2024](https://pubmed.ncbi.nlm.nih.gov/37847373/)).
- **El mismo día, primero fuerza:** +3.96 kg en el 1RM de pierna, sin perder capacidad aeróbica
  ([Murlasits, 2018](https://pubmed.ncbi.nlm.nih.gov/28783467/)).
- **Prueba del habla:** válida para guiar la intensidad en adultos jóvenes; 15 personas
  ([Quinn, 2011](https://pubmed.ncbi.nlm.nih.gov/21774751/)).
- **Ratos cortos:** bloques de hasta 5 min, dos o más veces al día, mejoraron la condición de personas
  inactivas ([Rodríguez, 2026](https://pubmed.ncbi.nlm.nih.gov/41057224/)). Útil para quien «no tiene
  tiempo».

## 5. Escalada

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 19 | [Stien, 2023](https://pubmed.ncbi.nlm.nih.gov/36636194/) · 5 estudios en el metaanálisis | Sumar fuerza específica mejora las pruebas de escalada más que solo escalar. | Baja-media | Mantener la fuerza para escalar |
| 20 | [Mundry, 2021](https://pubmed.ncbi.nlm.nih.gov/34188125/) · 30 escaladores | Suspensiones con 1.25 kg más por semana mejoraron el agarre; reducir la regleta no superó al control. | Baja-media | Progresar con peso |
| 21 | [Devise, 2022](https://pubmed.ncbi.nlm.nih.gov/35498522/) · 54 experimentados, 4 semanas | Al 80 % mejoran fuerza y resistencia; al 100 % solo fuerza; al 60 % solo resistencia. | Media-baja | 80 % como punto de partida |
| 22 | [López-Rivera, 2019](https://pubmed.ncbi.nlm.nih.gov/30988852/) · 26 avanzados | Las suspensiones intermitentes dieron más resistencia de agarre (45 % contra 34 %). | Baja | Variante para vías |
| 23 | [Gilmore, 2024](https://pubmed.ncbi.nlm.nih.gov/39560837/) | Cargas suaves y frecuentes igualaron a las máximas, y juntas sumaron. Datos retrospectivos de usuarios de una app. | Baja | Opción suave, sin prometer |

Sobre prevención de lesiones en escalada, la revisión disponible no llega a conclusiones
([Woollings, 2015](https://pubmed.ncbi.nlm.nih.gov/26009554/)). La app no debe prometerla.

## 6. Perder grasa y nutrición

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 24 | [Jayedi, 2024](https://pubmed.ncbi.nlm.nih.gov/39724371/) · 116 ensayos, 6 880 personas con sobrepeso u obesidad | Cada 30 min semanales de cardio: −0.52 kg y −0.56 cm de cintura. Cambios importantes desde 150 min; el efecto sigue hasta 300. | Moderada a alta | Meta de 150 min o más para perder grasa |

- **Déficit:** alrededor de 500 kcal al día frenó la ganancia de músculo, pero no la de fuerza. Para
  conservar músculo, no pasar de ahí ([Murphy, 2022](https://pubmed.ncbi.nlm.nih.gov/34623696/)).
- **Proteína:** más de ~1.6 g por kg al día ya no sumó masa magra
  ([Morton, 2018](https://pubmed.ncbi.nlm.nih.gov/28698222/)). La app reparte por porcentajes; podría
  mostrar también los gramos por kilo.

## 7. Sueño, guardias y recuperación

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 25 | [Craven, 2022 †](https://pubmed.ncbi.nlm.nih.gov/35708888/) · 69 publicaciones, 77 estudios | Dormir 6 h o menos bajó el rendimiento 7.56 % en promedio. Por la mañana casi no se notó; por la tarde sí. 89 % hombres. | Media | Si dormiste poco, sugerir entrenar temprano |
| 26 | [Morán-Navarro, 2017](https://pubmed.ncbi.nlm.nih.gov/28965198/) · 10 hombres | Llegar al fallo retrasó la recuperación 24–48 h. | Baja-media | Víspera sin fallo |

- **Rol 24×48.** Duermen menos justo antes de entrar (5.80 h) y la noche antes de salir (5.84 h)
  ([Billings, 2023](https://pubmed.ncbi.nlm.nih.gov/34989296/); 24 bomberos). La app pone lo pesado el
  día de salida, que llega tras una mala noche. Sigue siendo mejor que la víspera, pero conviene
  dormir primero si la noche fue mala. Esto último es deducción nuestra.
- **Recuperación tras fuerza.** En bomberos, parte de la fuerza y el salto siguió baja entre 24 y 72 h
  después; la edad no cambió la recuperación
  ([Trivisonno, 2021](https://pubmed.ncbi.nlm.nih.gov/34237392/)).
- **Siesta.** Mejora sobre todo el estado de alerta, hasta 2 h después, y mejor antes de la 1 p. m.
  Casi todo es de laboratorio ([Dutheil, 2021](https://pubmed.ncbi.nlm.nih.gov/34639511/)).
- **Entrenar de noche** no empeora el sueño, salvo quizá algo vigoroso que termine 1 h o menos antes
  de dormir ([Stutz, 2019](https://pubmed.ncbi.nlm.nih.gov/30374942/)).
- **Semana de descarga.** Parar una semana completa no dio más músculo y dejó menos fuerza
  ([Coleman, 2024](https://pubmed.ncbi.nlm.nih.gov/38274324/)). No hace falta programarla.
- **Dejar de entrenar** baja la fuerza, más cuanto más dura la pausa y en mayores de 65
  ([Bosquet, 2013](https://pubmed.ncbi.nlm.nih.gov/23347054/)). Al volver de vacaciones o incapacidad,
  empezar con menos peso. Cuánto menos sería convención de la app.

## 8. Calentar, estirar y prevenir lesiones

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 27 | [Lauersen, 2018](https://pubmed.ncbi.nlm.nih.gov/30131332/) · 6 ensayos, 7 738 personas de 12 a 40 años | Los programas de fuerza redujeron las lesiones deportivas a cerca de un tercio. | Media-alta en deportistas | Razón para incluir fuerza en toda meta |
| 28 | [Afonso, 2026](https://pubmed.ncbi.nlm.nih.gov/43066902/) · 19 estudios, más de 9 000 personas | Estirar no mostró efecto para prevenir lesiones. | Muy baja, según los autores | No prometer que estirar previene |
| 29 | [Van Hooren, 2018](https://pubmed.ncbi.nlm.nih.gov/29663142/) | El enfriamiento activo casi no mejora la recuperación, ni el dolor, ni previene lesiones. | Media (revisión narrativa) | Enfriamiento corto y opcional |
| 30 | [Behm, 2016](https://pubmed.ncbi.nlm.nih.gov/26642915/) | Estirar en estático 60 s o más por músculo baja el rendimiento 4.6 %; menos de 60 s, 1.1 %. | Media | Calentar en movimiento |

- **Calentar sí ayuda:** mejoró el 79 % de las medidas de rendimiento
  ([Fradkin, 2010](https://pubmed.ncbi.nlm.nih.gov/19996770/)).
- **Movilidad:** la fuerza mejoró el rango de movimiento igual que estirar, en 11 estudios
  ([Afonso, 2021](https://pubmed.ncbi.nlm.nih.gov/33917036/)).

## 9. Para que sirva a cualquiera

| N.º | Fuente | Qué encontró | Confianza | Para la app |
|---|---|---|---|---|
| 31 | [Borde, 2015](https://pubmed.ncbi.nlm.nih.gov/26420238/) · 25 ensayos, 65 años o más | Funcionó mejor: 2 días, 2–3 series, 7–9 repeticiones, 70–79 % del 1RM. | Baja-media (calidad pobre) | Plan de fuerza para mayores |
| 32 | [Cochrane, caídas, 2019](https://pubmed.ncbi.nlm.nih.gov/30703272/) · 108 ensayos, 23 407 personas | Equilibrio y ejercicios funcionales bajan las caídas 24 %. Con solo fuerza no está claro. | Alta | Bloque de equilibrio |
| 33 | [Colenso-Semple, 2023](https://pubmed.ncbi.nlm.nih.gov/37033884/) | No hay base para cambiar la fuerza según la fase del ciclo menstrual. | Media | No ofrecer planes por fase |

- **Embarazo:** la guía canadiense encontró beneficios moderados y ningún daño identificado
  ([Mottola, 2018](https://pubmed.ncbi.nlm.nih.gov/30337460/)). La app no está hecha para esta etapa:
  lo prudente es preguntarlo y remitir a su médico, no generar un plan.
- **Calor:** aclimatarse toma de 1 a 2 semanas de exposición repetida
  ([Racinais, 2015](https://pubmed.ncbi.nlm.nih.gov/26069301/)).

## Lo que no encontramos

- Un estudio que compare planes de entrenamiento para rol 24×48. Lo de víspera y salida es deducción.
- Un punto de corte de horas de sueño para cancelar una sesión. Los de 5 y 6 h siguen siendo
  convención de la app.
- Cuánto bajar el peso al volver de una pausa.
- Ensayos con bomberos de México. Los estudios son sobre todo de Estados Unidos, y casi todos hombres.
