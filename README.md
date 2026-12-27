# Gitet

Widget Android open-source per monitorare **issues aperte**, **pull request aperte** e **stelle** delle tue repository GitHub direttamente dalla schermata Home.

## Funzionalità
- **Selezione repository**: carica le tue repository (pubbliche, private e organizzazioni) e scegli quali mostrare sul widget.
- **Query GraphQL unica**: aggiorna tutte le repository selezionate in una singola chiamata HTTP a `https://api.github.com/graphql`, separando esattamente issues e pull request.
- **Sync automatico + manuale**: aggiornamento periodico tramite `WorkManager` (`15m`, `30m`, `1h`, `3h`) e pulsante di refresh rapido sul widget.
- **Widget ridimensionabile**: stile GitHub Dark, lista scrollabile, badge colorati per issues/PR/stelle e apertura diretta della repository su GitHub al tocco.
- **Configurazione Jetpack Compose**: UI Material 3 dark con ricerca repository e aggiunta rapida del widget alla Home.

## Installazione
1. Scarica l'APK dalla sezione [Releases](https://github.com/Carloj005/Gitet/releases).
2. Installa l'APK sul dispositivo Android (Android 8.0 / API 26 o superiore).
3. Apri **Gitet** e inserisci un GitHub Personal Access Token (PAT):
   - **Token classico**: scope `public_repo` (solo repo pubbliche) oppure `repo` (anche repo private); aggiungi `read:org` per repository di organizzazioni.
   - **Fine-grained token** (consigliato per permessi minimi): sola lettura (*Read-only*) su **Metadata**, **Issues** e **Pull requests**.
4. Premi **Carica repository**, seleziona le repository desiderate e tocca **Salva e aggiorna widget**.
5. Aggiungi il widget **Gitet** alla Home (o usa l'icona in alto a destra nell'app).

## Privacy e sicurezza
- Il token viene salvato localmente in `SharedPreferences` private (`MODE_PRIVATE`) ed è escluso da Cloud Backup e Device-to-Device transfer (`allowBackup="false"`, `dataExtractionRules`, `fullBackupContent`).
- L'app comunica esclusivamente con `https://api.github.com/graphql`. Nessun dato viene inviato a server di terze parti.
- I receiver interni per refresh e apertura link non sono esportati (`android:exported="false"`) e gli URL vengono validati (`https://github.com`).

## Build locale
Requisiti: JDK 17+ e Android SDK (`compileSdk 36`).

```bash
./gradlew assembleDebug
```

L'APK generato si trova in `app/build/outputs/apk/debug/app-debug.apk`.

## Licenza
Rilasciato sotto licenza [MIT](LICENSE).
