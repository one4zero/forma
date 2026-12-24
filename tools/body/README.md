# Фигура с мышцами

Скрипты, которыми из модели [Écorché](https://github.com/Charleeh/ecorche) получены файлы в `app/src/main/assets/body/`.
Для сборки приложения они не нужны.

- `flat/` — плоские виды спереди и сзади: карта «Мышцы за неделю», картинки «Поделиться», запасной вид без OpenGL.
- `live/` — лёгкая трёхмерная половина тела, которую приложение отражает и крутит.

Лицензия готовых файлов — CC BY-SA 4.0, источники и изменения перечислены в [THIRD_PARTY.md](../../THIRD_PARTY.md).

## Что нужно

Python 3.12 (numpy, scipy, opencv-python, scikit-image, numba, Pillow), Node.js, Edge или Chrome для показа.

Рабочая папка — `tools/body/work` или та, что указана в переменной `BODY_WORK`. Положите в неё `ecorche.glb`:
файл `model/ecorche.glb` из коммита `320805e06aee51e2e6f6b22533eb2a59d43f2d4d`. Версии Z-Anatomy, вышедшие
с 2027 года, брать нельзя: у них некоммерческая лицензия.

## Плоская фигура

Из папки `flat`:

```
python passes.py ../work/cfg
node render.mjs ../work/ecorche.glb ../work/buf ../work/cfg/c_mus.json    # и так же c_skin, c_abs, c_fas
python scan.py front
python scan.py back
python export.py ../work/layers ../../../app/src/main/assets/body
```

`paint.py` раскрашивает карты так же, как `BodyPainter` в приложении: на нём подбирались свет и цвет.

## Живая фигура

Нужны `work/cfg` и `work/layers` из предыдущего раздела: плоские карты подсказывают границы мышц.

```
sh live/chain.sh
```

Скрипты с `s1` по `s10` идут по порядку: чтение модели, поле расстояний до кожи, гладкая поверхность, упрощение
до 52 тысяч граней на половину, мышца под каждой точкой, границы групп, развёртка, карты, упаковка, таблица
видимости. Готовое лежит в `work/live/out`, в приложение файлы идут под другими именами:

| В `out` | В `assets/body/live` | Что внутри |
| --- | --- | --- |
| `body.bin` | `mesh.bin` | сетка половины тела, gzip |
| `body.ids.gz` | `ids.bin` | номер мышцы в каждой точке развёртки, gzip |
| `body_n.webp` | `normal.webp` | направление поверхности мышц |
| `body_d.webp` | `detail.webp` | складки, волокна, плотность к сухожилиям |
| `body.vert`, `body.frag`, `body.json` | так же | шейдеры, размер карт и какие мышцы видно под каким углом |

Посмотреть: `python live/show.py app` (поворот по кругу), `python live/zoom.py` (крупно),
`python live/chk_over.py` (не наложились ли части развёртки друг на друга).
