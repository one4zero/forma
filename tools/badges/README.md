# Значки достижений

Значки нарисованы кодом: формы заданы полями расстояний, металл и эмаль считает шейдер. Скрипты делают карты
для `app/src/main/assets/badges/`; для сборки приложения они не нужны.

- `src/badges.py`, `src/set_a.py` … `set_d.py` — рисунки: одна функция на значок, её имя — id достижения.
  `_f` в конце — тот же значок с другим весом.
- `src/motion.py` и `OWN` в файлах рисунков — собственное движение каждого значка.
- `src/geo.py`, `src/forge.py`, `src/kit.py` — фигуры, рельеф, металлы.
- `shader/badge_core.glsl` — свет. Из него `export.py` собирает шейдер для Android 13 и новее.
- `fonts/outfit.ttf` — шрифт цифр, [SIL OFL 1.1](fonts/OFL-Outfit.txt).

Нужны Python 3.12 (numpy, scipy, opencv-python, numba, Pillow) и Edge или Chrome.

```
python src/look.py "w1 w10" 512              # быстрый просмотр
python src/motion.py w1                      # кадры движения
python sheet.py all.png                      # все на одном листе
python export.py ../../app/src/main/assets/badges [id …]
python samples.py ../../app/src/test/resources/badge_motion.csv
```

Движение в приложении — перенос тех же формул в `BadgeMotion.kt`. После правок обновите `badge_motion.csv`:
по нему `BadgeMotionTest` сверяет числа.
