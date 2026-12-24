#!/bin/sh
# Сборка с нуля. sh chain.sh [шаг сетки, мм] [граней на половину]
set -e
cd "$(dirname "$0")"
export PYTHONDONTWRITEBYTECODE=1 PYTHONIOENCODING=utf-8 NUMBA_NUM_THREADS=8
python s1_load.py
[ "$1" = skip ] || python s2_volume.py "${1:-1.5}"
python s3_skin.py
python s4_light.py "${2:-52000}"
python s5_rays.py
python s6_groups.py
python s7_uv.py 1024 1024 1.15
python s8_bake.py
python s9_export.py
python s10_visible.py
