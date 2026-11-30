# Обновление Gradle checksums

Этот файл — короткая памятка для `gradle/verification-metadata.xml` и checksum Gradle
wrapper. Dependency verification описана в
[официальной документации Gradle](https://docs.gradle.org/9.5.0/userguide/dependency_verification.html).

## После очистки `build/` или `~/.gradle`

Повторно генерировать checksums **не нужно**. Они хранятся в Git, а не в build/cache.
Если metadata случайно удалена или изменена, сначала восстановите проверенный снимок:

```bash
git restore gradle/verification-metadata.xml gradle/wrapper/gradle-wrapper.properties
```

После очистки кэша обычная команда заново скачает artifacts и сверит их с сохранёнными
SHA-256:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug \
  --no-daemon --max-workers=1 \
  -Pkotlin.compiler.execution.strategy=in-process
```

На Windows используйте `gradlew.bat` и PowerShell continuation `` ` `` вместо `\`.
`--refresh-dependencies` после физического удаления кэша не нужен.

## После обновления зависимости или toolchain

Запускайте запись сразу для полного набора build-вариантов, а не исправляйте по одному
artifact из последовательных ошибок:

```bash
./gradlew --write-verification-metadata sha256 \
  testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest assembleRelease \
  --no-daemon --max-workers=1 \
  -Pkotlin.compiler.execution.strategy=in-process
```

Режим записи добавляет новые записи в существующий файл. Он не удаляет checksum старых
версий автоматически. Сразу просмотрите результат:

```bash
git diff -- gradle/verification-metadata.xml
xmllint --noout gradle/verification-metadata.xml
```

Затем повторите canonical без режима записи и выполните в Android Studio
`File → Sync Project with Gradle Files`.

## Android Studio sources и Javadoc

Studio может отдельно запросить `*-sources.jar`, `*-javadoc.jar` и Kotlin
`*-gradle813-sources.jar` через временные `detachedConfiguration`. Обычная CLI-сборка не
обязана увидеть эти artifacts заранее. Если Sync нашёл новый файл:

1. Откройте указанный `build/reports/dependency-verification/.../dependency-verification-report.html`.
2. Убедитесь, что координаты и repository ожидаемые.
3. Для указанного локального файла вычислите SHA-256:

```bash
shasum -a 256 /полный/путь/к/artifact.jar
```

4. Добавьте checksum в соответствующий `component/artifact` внутри
   `gradle/verification-metadata.xml` и повторите Sync.

Не добавляйте wildcard trust для всех sources/Javadoc: текущая политика проекта требует
точные checksum. При крупном обновлении сначала выполните полную CLI-команду выше — тогда
ручными останутся только действительно IDE-specific artifacts.

## Checksum Gradle wrapper

После смены версии Gradle получите checksum только с официального endpoint:

```bash
GRADLE_VERSION=9.5.0
curl -fsSL \
  "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip.sha256"
```

Запишите значение в `gradle/wrapper/gradle-wrapper.properties`:

```properties
distributionSha256Sum=<полученный SHA-256>
```

## Что обязательно проверить

- В diff нет неожиданных group/module/version и сторонних repositories.
- Критичные artifacts Gradle, AGP, Kotlin и AAPT2 сверены с official endpoint или
  независимой повторной загрузкой.
- Обычный canonical проходит без `--write-verification-metadata`.
- Реальный Android Studio Sync проходит в strict mode.

Автогенерация фиксирует checksum того файла, который repository отдал сейчас. Она ускоряет
обновление metadata, но сама по себе не доказывает, что скачанный artifact безопасен.
