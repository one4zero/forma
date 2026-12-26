# Лицензии сторонних материалов

В репозитории и в APK есть материалы со своими лицензиями. Условия ниже относятся только к перечисленным файлам, код приложения под них не подпадает. Те же тексты есть в приложении: «Профиль» → «О приложении» → «Лицензии».

## Фигура с мышцами: CC BY-SA 4.0

К чему относится:

- `app/src/main/assets/body/`: карты света, номера групп мышц и трёхмерная сетка (`live/`), в репозитории и внутри APK;
- картинки, которыми можно поделиться из приложения и на которых есть эта фигура;
- скриншоты приложения, на которых видна фигура.

Лицензия: Creative Commons «С указанием авторства — С сохранением условий» 4.0 Международная, https://creativecommons.org/licenses/by-sa/4.0/legalcode.ru (английский текст: https://creativecommons.org/licenses/by-sa/4.0/legalcode.en).

Источники:

- Écorché (https://github.com/Charleeh/ecorche), CC BY-SA 4.0. Based on BodyParts3D, © The Database Center for Life Science, CC BY 4.0, and Z-Anatomy by Gauthier Kervyn, CC BY-SA 4.0.
- BodyParts3D, © The Database Center for Life Science licensed under CC Attribution 4.0 International. https://dbarchive.biosciencedbc.jp/en/bodyparts3d/ Лицензия: https://creativecommons.org/licenses/by/4.0/
- Z-Anatomy, the libre 3D atlas of anatomy (Kousaku Okubo, Gauthier Kervyn), CC BY-SA 4.0. https://www.z-anatomy.com/

Взят файл `model/ecorche.glb` из коммита `320805e06aee51e2e6f6b22533eb2a59d43f2d4d`, sha256 `9744d3dffced835961104447d23a781ad469588289ce322d84d000e0d498326c`. Что менял автор Écorché, перечислено в его [ATTRIBUTION.md](https://github.com/Charleeh/ecorche/blob/320805e06aee51e2e6f6b22533eb2a59d43f2d4d/ATTRIBUTION.md).

Что изменено для KuwatUp (скрипты в `tools/body/`):

- сделаны плоские виды спереди и сзади и лёгкая трёхмерная сетка: гладкая кожа с картами мышц, одна половина тела, вторая зеркальная;
- мышцы, кисти и стопы увеличены на несколько миллиметров;
- голова сглажена до манекена, рельеф кистей и стоп смягчён;
- отдельные структуры сведены в 19 групп мышц, границы пресса и поясницы уточнены;
- свет, блики и затенение посчитаны заново;
- цвет по нагрузке накладывает приложение.

Изменённые картинки и сетка выпущены под той же лицензией CC BY-SA 4.0, дополнительных условий и технической защиты на них нет. Материалы даны как есть, без гарантий. Это не медицинское изделие. Авторы моделей не связаны с KuwatUp и не одобряли её.

Подпись на картинках, которыми делятся: «Фигура: Écorché, BodyParts3D © DBCLS, Z-Anatomy, с изменениями. CC BY-SA 4.0, github.com/Charleeh/ecorche».

## Шрифты: SIL Open Font License 1.1

- Sofia Sans, `app/src/main/res/font/sofia_sans.ttf`. Copyright 2019 The Sofia Sans Project Authors (https://github.com/lettersoup/Sofia-Sans)
- Sofia Sans Semi Condensed, `app/src/main/res/font/sofia_semi.ttf`: основной шрифт приложения. Copyright 2019 The Sofia Sans Project Authors (https://github.com/lettersoup/Sofia-Sans)
- Outfit, `tools/badges/fonts/outfit.ttf`: цифры на значках, в приложение попадают картинками. Copyright 2021 The Outfit Project Authors (https://github.com/Outfitio/Outfit-Fonts)

This Font Software is licensed under the SIL Open Font License, Version 1.1. This license is available with a FAQ at: https://openfontlicense.org

Файлы шрифтов взяты из Google Fonts без изменений. Полный текст лицензии Sofia Sans лежит в `app/src/main/assets/licenses/` и попадает в APK, Outfit — в `tools/badges/fonts/`.

## In English

The figure images and 3D mesh in `app/src/main/assets/body/` and the pictures shared from the app are adapted from Écorché (https://github.com/Charleeh/ecorche), CC BY-SA 4.0, based on BodyParts3D, © The Database Center for Life Science, CC BY 4.0, and Z-Anatomy by Gauthier Kervyn, CC BY-SA 4.0. Changes: front and back renders and a light 3D mesh with baked maps; muscles, hands and feet slightly enlarged; structures merged into 19 muscle groups; head, hands and feet smoothed; lighting recomputed; colours added by the app. These images and the mesh are licensed under CC BY-SA 4.0 (https://creativecommons.org/licenses/by-sa/4.0/). They come as is, without warranties. None of these authors is connected with KuwatUp or endorses it. These terms do not cover the app's code.
