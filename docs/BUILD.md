# Android-Testversion bauen

[Zur Startseite](../README.md) · [Alle Versionen](VERSIONEN.md) · [Android-Workflow](../.github/workflows/android.yml)

## Umgebung

Der Quellstand 0.9.30 verwendet JDK 17, Gradle 8.9, Android SDK Platform 35 und Build Tools 35.0.0. Für die Installation per ADB werden außerdem die Android Platform Tools benötigt. Die App unterstützt Android ab 8.0 (API 26). Für die Datenübernahme zu 1.x ist Android 9 erforderlich.

## Quellstand und Edition wählen

Für den unveränderten Stand einer Version zuerst den entsprechenden Tag auschecken. Für **CAR Test 0.9.30** im Projektordner ausführen.

```sh
git switch --detach v0.9.30
gradle --no-daemon -Pedition=CAR :app:hostTests :app:lintDebug :app:assembleDebug
```

Die APK liegt unter `app/build/outputs/apk/debug/app-debug.apk`. Vor dem Bau einer weiteren Edition die Datei unter einem eindeutigen Namen sichern.

| Gradle-Option bei 0.9.30 | Paketendung |
| --- | --- |
| `-Pedition=CAR` | `.obdlab` |
| `-Pedition=Motorcycle` | `.motorcycle` |
| `-Pedition=LKW` | `.lkw` |
| `-Pedition=Lab` oder keine Editionsangabe | `.recovered` |
| `-Pedition=Lab -PparallelLab` | `.preview` |

## Signaturen und historische Builds

Ein lokaler Debug-Build verwendet den Debug-Schlüssel der jeweiligen Entwicklungsumgebung. Auch frische GitHub-Runner erzeugen eigene Schlüssel. Das erklärt, warum sich Testdateien mit gleichem Paketnamen nicht immer gegenseitig aktualisieren lassen. Die [Release-Seiten](https://github.com/Funkenflug-Innovation-Laboratories/MorliDrive/releases) enthalten die erhaltenen APKs und Prüfsummen.

Die frühere [Build-Anleitung für die Original-App](https://github.com/Funkenflug-Innovation-Laboratories/MorliDrive/blob/v0.9.30/docs/BUILD.md) dokumentiert die damalige Signierung. Die Spurfalke-Editionen ab 1.0 haben eigene Paketkennungen und eine eigene Signatur.
