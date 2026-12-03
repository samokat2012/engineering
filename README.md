# 404 Engineering 1.0

Серверный плагин для Purpur/Paper 26.x: Стол конструкций, производство по чертежам, транспорт (первый — двухместный самолёт).
Java + Bedrock (Geyser/Floodgate). Клиентские моды не нужны.

## Сборка JAR
1. Загрузите содержимое этой папки в GitHub-репозиторий.
2. Вкладка **Actions → Build plugin** (запускается при каждом push). Скачайте артефакт `Engineering404` → `Engineering404-1.0.0.jar`.
3. Если версия API/Java сервера другая — поменяйте `paper.version` и `java.release` в `pom.xml` и `api-version` в `plugin.yml`.
Локально: `mvn package` (JDK 25).

## Установка
1. JAR → `plugins/`. Запустите сервер, появятся `config.yml`, `blueprints.yml`, `vehicles.yml`.
2. **Java**: `404Engineering_Java_ResourcePack.zip` → в `server.properties` (`resource-pack=` + `resource-pack-sha1=`) на ваш хостинг пака, либо вручную в клиент.
3. **Bedrock**: Geyser → `plugins/Geyser-*/packs/` положите `404Engineering_Bedrock.mcpack`; `eng404_items.json` → `plugins/Geyser-*/custom_mappings/`. Перезапустите Geyser.
4. Выдача: `/eng give table`, `/eng give vehicle plane_two_seat`. Стол крафтится: `III / PCP / LLL` (I железо, P бумага, C верстак, L доски).

## Игра
- Стол: ПКМ — меню, ЛКМ — забрать (владелец, без активного задания).
- Самолёт: ПКМ — сесть, Shift+ПКМ или ЛКМ (на Bedrock — «удержать/ударить») — меню (топливо, доступ, забрать). Команда `/eng menu` работает рядом с самолётом.
- Управление: W/S газ/тормоз, A/D повороты, Пробел/Shift подъём/снижение. На Bedrock дополнительно: взгляд вверх/вниз = подъём/снижение (`bedrock.look-pitch-climb`).
- Топливо: уголь, 1 шт = 8 с, бак 128 шт (1024 с). Без топлива — планирование с управлением курсом.
- Доступ: `/eng trust <игрок> <passenger|pilot>`, `/eng untrust`, `/eng mode <owner|trusted|public>` или меню.

## Расширение
- Чертёж: добавьте запись в `blueprints.yml` (категория, материалы, время, `result`).
- Транспорт: запись в `vehicles.yml` + при необходимости новый `VehicleController` (`plugin.controllers().put("truck", ...)`).
- Новый тип результата чертежа: `plugin.results().put("kind", provider)`.
- Топливо: раздел `fuels` в `config.yml` + `fuel.accepted` у транспорта.

## Что НЕ проверено (нужны реальные тесты)
Код не компилировался и не запускался в среде разработки. До тестов на Java и Bedrock нельзя считать проверенным:
- компиляцию под вашу сборку Purpur 26.3;
- ориентацию/масштаб моделей (`model-yaw-offset`, `center-lift`, высота сидений в `vehicles.yml`);
- ввод Bedrock через Geyser (`Player#getCurrentInput`), посадку/высадку, GUI;
- Bedrock: крен/тангаж и вращение пропеллера через attachable (best effort); геометрию лучше пере-экспортировать в Blockbench (*Export Bedrock Geometry*) при артефактах;
- анимации стола из .bbmodel не используются (только статичная модель + частицы/звук при работе).
