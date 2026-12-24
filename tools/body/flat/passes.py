# Настройки проходов render.mjs: мышцы, кожа, маски пресса и фасции. python passes.py <куда>
import json,os,sys
os.makedirs(sys.argv[1],exist_ok=True); os.chdir(sys.argv[1])
INF=[["Linea alba",.0005],["pectoralis major",.008],["deltoid",.0095],["biceps brachii|brachialis|triceps brachii",.0085],["latissimus|trapezius|infraspinatus|teres|rhomboid",.0055],
 ["gluteus maximus",.007],["rectus femoris|vastus|biceps femoris|semitend|semimemb|gluteus|gastrocnemius|soleus",.0075],["adductor|gracilis|pectineus|sartorius|tensor|iliotibial",.004],
 ["foot|toe|hallucis|calcaneal|metatars|tarsal|calcaneus|talus|navicular|cuneiform|cuboid|fibularis|tibialis|digitorum longus",.004],
 ["hand|finger|thumb|metacarp|carpal|pollicis|scaphoid|lunate|hamate|capitate|trapezium|trapezoid|triquetral|pisiform|interossei|lumbrical|retinaculum|digiti minimi",.004],
 ["carpi|brachioradialis|pronator|palmaris|digitorum|supinator|anconeus|indicis",.0045]]
#        y     x     z   — рост 1.76 м, стопы на нуле
SHAPE=[[0,1.0,1.0],[.12,1.0,1.0],[.36,1.035,1.03],[.52,1.0,1.0],[.74,1.02,1.02],[.95,.985,1.0],[1.08,.965,.97],[1.22,1.02,1.0],[1.36,1.075,1.02],[1.46,1.065,1.0],[1.54,1.0,1.0],[1.80,1.0,1.0]]
C=dict(inflate=INF,shape=SHAPE,head=[1.475,.945],drop="Abdominal part of .* pectoralis major")
json.dump(C,open('c_mus.json','w')); json.dump(dict(C,only="rectus abdominis",tag="abs"),open('c_abs.json','w')); json.dump(dict(C,only="thoracolumbar",tag="fascia"),open('c_fas.json','w'))
json.dump(dict(C,all=.004,plus=.0045,tag="skin",tagz=1),open('c_skin.json','w'))
