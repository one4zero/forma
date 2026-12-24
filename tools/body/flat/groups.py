# Какие структуры модели входят в какую группу. Порядок групп — тот же, что в BodyModel.ORDER; 0 — не мышца.
import re
R=[('CHEST','Грудные','pectoralis major'),('FRONT_DELTS','Передняя дельта','Clavicular part of .* deltoid'),('SIDE_DELTS','Средняя дельта','Acromial part of .* deltoid'),('REAR_DELTS','Задняя дельта','Spinal part of .* deltoid'),
('BICEPS','Бицепс','biceps brachii|brachialis$'),('TRICEPS','Трицепс','triceps brachii|anconeus'),
('FOREARMS','Предплечья','brachioradialis|carpi|pronator|palmaris|flexor digitorum (superf|prof)|extensor digitorum( \\(2\\))?$|extensor digiti minimi|extensor indicis|pollicis longus|extensor pollicis brevis|supinator'),
('ABS','Пресс','rectus abdominis'),('OBLIQUES','Косые мышцы','external oblique|serratus anterior'),('TRAPS','Трапеции','(Descending|Transverse) part of .* trapezius'),
('UPPER_BACK','Верх спины','Ascending part of .* trapezius|infraspinatus|teres|rhomboid|supraspinatus'),('LATS','Широчайшие','latissimus'),
('LOWER_BACK','Поясница','thoracolumbar|iliocostalis lumborum|longissimus thoracis|serratus posterior inf|multifidus lumborum'),('GLUTES','Ягодичные','gluteus maximus'),
('ABDUCTORS','Отводящие','gluteus medius|gluteus minimus|tensor fasc'),('QUADS','Квадрицепс','rectus femoris|vastus|sartorius'),('ADDUCTORS','Приводящие','adductor (longus|magnus|brevis|minimus)|gracilis|pectineus'),
('HAMSTRINGS','Бицепс бедра','biceps femoris|semitend|semimemb'),('CALVES','Икры','gastrocnemius|soleus')]
KEYS=[r[0] for r in R]; IDX={k:i+1 for i,k in enumerate(KEYS)}; RU={r[0]:r[1] for r in R}
def of(n):
    if re.search('foot|hallucis',n): return 0
    return next((i+1 for i,r in enumerate(R) if re.search(r[2],n)),0)
