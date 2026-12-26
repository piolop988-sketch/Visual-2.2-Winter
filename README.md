# Pulse Visual 2.2 — Winter Edition (Fabric 1.21.11)

Финальная сборка, объединяющая зимнюю атмосферу **Pulse Visual** и перенесённые модули из **NexusPVP** (полностью адаптированные под **Minecraft 1.21.11 Fabric**).

## Что перенесено и улучшено в 2.2

- **SwingAnimations + ViewModel (`MixinHeldItemRenderer`)** — 6 стилей анимации удара (`1.7`, `Smooth`, `Sigma`, `Spin`, `Push`, `Down`) и смещение руки, адаптированные под `RotationAxis` и `1.21.11`.
- **AttackVignette** — виньетка по краям экрана, переходящая из красного в зелёный (в **Winter Mode**: рубин → золото → изумруд) по кулдауну удара со вспышкой готовности.
- **HitSounds** — 7 звуков (`Bell`, `Ding`, `Skeet`, `Pop`, `Crit`, `Anvil`, `Orb`) с ростом тона в комбо (`ComboPitch`).
- **TrajectoryPreview** — баллистическая траектория для перлов, лука, арбалета, трезубца, зелий, снежков и яиц (`RaycastContext` + `ProjectileUtil.raycast`) и маркер приземления.
- **JumpCircles v2** — расширение по `Math.sin`, срабатывание **при прыжке и приземлении**, стиль **`DoubleWave`** и морозные кольца со снежинками.
- **JumpParticles v2** — 3 паттерна разлёта (`Burst`, `SpiralVortex`, `RingBurst`).
- **Ambience (CustomTime)** — переключение на зимнюю ночь (`18000`) + безопасный `Fullbright`.
- **Rainbow Wave** — плавно бегущий градиент по `ArrayList` и `Watermark`.
- **Зимние эффекты**: `Winter Frost` и `New Year` темы, снегопад в мире и в ClickGUI, мерцающая гирлянда, новогодний салют при убийстве, `Sword Slash`, `Trails`, `Body Glow`, `Target HUD`, `Keystrokes + CPS`, `Armor HUD`, `Potion HUD`, `Cooldowns`, `Zoom (C)`.

## Управление
- **Right Shift** — меню **Pulse Visual 2.2 Winter**
- **C** (удерживать) — **Zoom**

## Сборка в `.jar`
1. **GitHub Actions (рекомендуется)**: загрузите все файлы (вместе с `.github/workflows/build.yml`) в новый репозиторий на GitHub → вкладка **Actions** → **Run workflow** → скачайте `.jar` из **Artifacts**.
2. **Локально**: установите **JDK 21** и **Gradle 8.14+**, запустите `build.bat` (Windows) или `./build.sh` (Linux/macOS).
