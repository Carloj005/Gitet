# ClayGet

Widget Android che si connette a GitHub (via GraphQL API) e mostra **issues aperte**, **pull request aperte** e **stelle** delle repository selezionate.

## Funzionalità
- Caricamento repository (pubbliche, private, org) tramite GitHub Personal Access Token (`repo`)
- Ricerca e selezione multipla delle repository
- Batch query GraphQL unica per aggiornare tutte le repo selezionate
- Aggiornamento automatico con `WorkManager` (`15m`, `30m`, `1h`, `3h`) + refresh manuale sul widget
- Widget ridimensionabile in stile GitHub Dark con link diretto alla repository al tocco

## Build locale
```bash
gradle assembleDebug
```
APK generato in `app/build/outputs/apk/debug/app-debug.apk`.
