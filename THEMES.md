# Creare un tema per KTM DashOS

Da **0.4.35**, Galaxy e Global possono importare temi del cruscotto senza aggiornare o rifirmare l'APK. I temi cambiano l'aspetto in orizzontale, non la telemetria, i dati dei Trip o il comportamento delle spie. Retro 7 ha un effetto di azzeramento e un feedback tattile dedicati al Trip, senza cambiare quali dati vengono azzerati. In verticale si vede il Classico, anche se hai scelto un altro tema per il cruscotto orizzontale.

## Prova in tre passaggi

1. Scarica [Rally Blu](themes/rally-blu.json) e fanne una copia. Aprila in un editor di testo (ad esempio Blocco note) e cambia il valore di `name` e un colore.
2. Salva il file con estensione `.json` e codifica UTF-8. Copialo sul telefono, ad esempio in Download.
3. A moto ferma, tieni premuto **OBD → Manutenzione → Tema cruscotto → Importa tema** e seleziona il file. Il tema viene attivato subito. Per tornare indietro, seleziona **Classico**; puoi selezionare anche **Rilievo 3D**, già incluso.

Puoi salvare fino a otto temi importati. Importandone uno con lo stesso nome sostituisci quello importato in precedenza, senza modificare i temi integrati. Condividi il JSON, non l'APK.

## Personalizzare i colori nell'app (0.4.36)

Seleziona prima **Classico**, **Rilievo 3D**, **Retro 7** o un tema personale. Riapri
**Manutenzione > Tema cruscotto > Personalizza colori**. Scegli un elemento dal
menu, modifica tonalità, saturazione e luminosità oppure digita un valore
`#RRGGBB`. L'anteprima usa dati simulati, incluso il valore 100 km/h.
Le cifre della velocità hanno un proprio colore, indipendente dal contagiri e
dall'unità km/h. Se il contrasto è basso compare un avviso, ma puoi salvare lo stesso.

**Predefinito** ripristina i colori del tema di partenza, anche se era importato o personale.
**Salva tema** crea e seleziona una copia con un nuovo nome; non sovrascrive i temi
già presenti. **Annulla** lascia il tema selezionato e la sua palette intatti.
Ci sono fino a otto posti condivisi per temi importati e creati nell'app.

## Formato 1

I campi obbligatori sono `schema: 1` e `name` (1–32 caratteri). Il resto è facoltativo e usa i valori di Rilievo 3D. Il file va compilato come un singolo oggetto JSON, senza chiavi estranee, con un limite di 8 KiB. Non supporta script, immagini, URL o altre risorse esterne.

- `style`: `"relief"` (predefinito), `"classic"` o `"retro7"`. I temi esistenti senza questo campo continuano a usare Rilievo 3D.
- `tachometer`: `"hook"` per l'uncino o `"straight"` per una barra orizzontale. Questo campo e le coordinate di `layout` si applicano allo stile `relief`; Classico e Retro 7 conservano la loro geometria.
- `colors`: valori esadecimali opachi nel formato `#RRGGBB`. `background` è lo sfondo; `panelTop` e `panelBottom` danno rilievo ai riquadri; `accent` colora contagiri e unità km/h; `gear` colora le marce; `track` colora i tasselli spenti; `speed` colora solo le cifre della velocità ed è bianco se omesso. Usa sfondi scuri e accenti chiari: DashOS mostra un avviso nell’editor se il contrasto è basso, senza bloccare il tema.
- `layout`: posizioni e misure sulla griglia orizzontale 880 × 360 interna al cruscotto. I valori sono interi, non millimetri né pixel fisici.

| Campo | Valore base | Intervallo | Effetto |
| --- | ---: | --- | --- |
| `speedX` | 455 | 433–477 | Centro della velocità; l'unità mantiene un proprio punto fisso. |
| `rpmX` | 204 | 173–228 | Centro della lettura numerica dei giri. |
| `gearX` | 779 | 744–799 | Centro del riquadro marcia. |
| `speedSize` | 141 | 105–150 | Dimensione massima delle cifre della velocità; può essere ridotta per riservare spazio a tutte e tre le cifre. |
| `gearSize` | 94 | 70–105 | Dimensione della marcia. |
| `segments` | 36 | 24–48 | Numero dei tasselli. |
| `lean` | 12 | 5–24 | Inclinazione del tratto ascendente a bassi giri (solo con l'uncino). |

La prova più utile: apri **Modalità demo** da Manutenzione e controlla che velocità e unità siano leggibili con due e tre cifre. Non è necessario collegare la moto.
