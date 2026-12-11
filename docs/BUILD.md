# Build und Release

## Umgebung

- JDK 17, Android SDK Platform 35, Android SDK Build Tools 35.0.0, Gradle 8.9 und Android Gradle Plugin 8.7.3
- `JAVA_HOME` auf das JDK setzen und `ANDROID_HOME` auf das SDK. Alternativ kann in der ignorierten Datei `local.properties` der SDK-Pfad mit `sdk.dir` gesetzt werden.
- Mit den Android SDK Command-line Tools die Pakete `platforms;android-35`, `build-tools;35.0.0` und für ADB `platform-tools` installieren.
- `minSdk` ist 26 und `targetSdk` ist 35. Das Projekt verwendet Java und Android-Framework-APIs. Es enthält keine nativen Bibliotheken oder ABI-Filter.

Auf dem vorbereiteten Windows-PC aus dem Projektordner starten:

```powershell
$toolchain = Join-Path (Split-Path (Get-Location).Path) 'MorliDrive-Toolchain'
$env:JAVA_HOME = Join-Path $toolchain 'jdk-17.0.21.1+2'
$env:ANDROID_HOME = Join-Path $toolchain 'android-sdk'
$env:ANDROID_USER_HOME = Join-Path $toolchain 'android-user'
$env:Path = (Join-Path $toolchain 'gradle-8.9\bin') + ';' + $env:Path
```

```sh
gradle --no-daemon :app:hostTests :app:lintDebug :app:assembleDebug
```

GitHub Actions führt diesen Build bei Pushes und Pull Requests aus. Der Debug-Build ist als Workflow-Artefakt verfügbar. Die Debug-Signatur eines frischen Runners kann sich ändern.

Über **Actions → Android tests and debug APK → Run workflow** mit aktivierter Option `device_tests` laufen zusätzlich die Emulator-Tests für Android 8, 10 und 17. Das Skript `tests/android-smoke.sh` ist für frisch gestartete Testemulatoren bestimmt. Es verändert deren Berechtigungen, Netzstatus und Anzeigeeinstellungen und legt einen Testbeleg an.

## Signierten Release-Build erstellen

Für den Release-Build werden `MORLI_RELEASE_KEYSTORE` und `MORLI_RELEASE_STORE_PASSWORD` im lokalen Build-Prozess gesetzt. Der Keystore verwendet PKCS#12 mit Alias `morlidrive` und einem gemeinsamen Passwort für Store und Schlüssel.

Auf dem Windows-Build-PC liegt der Keystore neben dem Projektordner im Ordner `MorliDrive-Signing`. Das Passwort liegt dort mit Windows-DPAPI für das aktuelle Windows-Konto verschlüsselt. Dieser Ordner gehört weder ins Repository noch in ein GitHub-Artefakt. Für einen PC-Wechsel vorab den Keystore und eine aus dem aktuellen Konto erzeugte, portable Sicherung des Passworts im eigenen Passworttresor ablegen. Die DPAPI-Datei allein ist dafür ungeeignet.

```powershell
$signing = Join-Path (Split-Path (Get-Location).Path) 'MorliDrive-Signing'
$env:MORLI_RELEASE_KEYSTORE = Join-Path $signing 'release.p12'
$secret = Get-Content -Raw (Join-Path $signing 'release.dpapi') | ConvertTo-SecureString
$env:MORLI_RELEASE_STORE_PASSWORD = [Net.NetworkCredential]::new('', $secret).Password
try {
    gradle --no-daemon :app:hostTests :app:assembleRelease
    if ($LASTEXITCODE -ne 0) { throw 'Release-Build fehlgeschlagen' }
} finally {
    Remove-Item Env:MORLI_RELEASE_STORE_PASSWORD, Env:MORLI_RELEASE_KEYSTORE
}
```

Prüfe die Release-APK vor dem Upload mit `apksigner verify --verbose --print-certs`. SHA-256 des erwarteten Release-Zertifikats:

```text
7a6996de3a35b08426c9341aa5e3a9e77aa1d5ab7af06e232c0c3d1b6dfa49a2
```

Für kommende Versionen den `versionCode` erhöhen und `versionName` setzen. Den geprüften Commit mit `v<versionName>` taggen und signierte Release-APK, Debug-APK und SHA-256-Prüfsummen an das private GitHub Release hängen. Die Release-Signatur erfolgt lokal, sodass GitHub keinen Signaturschlüssel benötigt.
