# Copyright (c) 2026 AvoraCore. All Rights Reserved.
# Road parts, connecting lines and mast lamps. Clears the area north of the player: 31 wide, 27 long.
fill ~-15 ~0 ~-27 ~15 ~6 ~-1 air strict
fill ~-15 ~-1 ~-27 ~15 ~-1 ~-1 avoraroads:asphalt
fill ~-14 ~-1 ~-8 ~-10 ~-1 ~-8 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_line",color:"white",rotation:0}}
fill ~-14 ~-1 ~-6 ~-10 ~-1 ~-6 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_line",color:"white",rotation:0}}
fill ~-14 ~-1 ~-4 ~-10 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_line",color:"white",rotation:0}}
fill ~-14 ~-1 ~-8 ~-14 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_line",color:"white",rotation:0}}
fill ~-12 ~-1 ~-8 ~-12 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_line",color:"white",rotation:0}}
fill ~-10 ~-1 ~-8 ~-10 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_line",color:"white",rotation:0}}
fill ~-8 ~-1 ~-8 ~-4 ~-1 ~-8 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thin",color:"white",rotation:0}}
fill ~-8 ~-1 ~-6 ~-4 ~-1 ~-6 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thin",color:"white",rotation:0}}
fill ~-8 ~-1 ~-4 ~-4 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thin",color:"white",rotation:0}}
fill ~-8 ~-1 ~-8 ~-8 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thin",color:"white",rotation:0}}
fill ~-6 ~-1 ~-8 ~-6 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thin",color:"white",rotation:0}}
fill ~-4 ~-1 ~-8 ~-4 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thin",color:"white",rotation:0}}
fill ~-2 ~-1 ~-8 ~2 ~-1 ~-8 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thick",color:"red",rotation:0}}
fill ~-2 ~-1 ~-6 ~2 ~-1 ~-6 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thick",color:"red",rotation:0}}
fill ~-2 ~-1 ~-4 ~2 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thick",color:"red",rotation:0}}
fill ~-2 ~-1 ~-8 ~-2 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thick",color:"red",rotation:0}}
fill ~0 ~-1 ~-8 ~0 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thick",color:"red",rotation:0}}
fill ~2 ~-1 ~-8 ~2 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_thick",color:"red",rotation:0}}
fill ~4 ~-1 ~-8 ~8 ~-1 ~-8 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_dashed",color:"white",rotation:0}}
fill ~4 ~-1 ~-6 ~8 ~-1 ~-6 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_dashed",color:"white",rotation:0}}
fill ~4 ~-1 ~-4 ~8 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_dashed",color:"white",rotation:0}}
fill ~4 ~-1 ~-8 ~4 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_dashed",color:"white",rotation:0}}
fill ~6 ~-1 ~-8 ~6 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_dashed",color:"white",rotation:0}}
fill ~8 ~-1 ~-8 ~8 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_dashed",color:"white",rotation:0}}
fill ~10 ~-1 ~-8 ~14 ~-1 ~-8 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_double",color:"yellow",rotation:0}}
fill ~10 ~-1 ~-6 ~14 ~-1 ~-6 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_double",color:"yellow",rotation:0}}
fill ~10 ~-1 ~-4 ~14 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_double",color:"yellow",rotation:0}}
fill ~10 ~-1 ~-8 ~10 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_double",color:"yellow",rotation:0}}
fill ~12 ~-1 ~-8 ~12 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_double",color:"yellow",rotation:0}}
fill ~14 ~-1 ~-8 ~14 ~-1 ~-4 avoraroads:asphalt[marked=true]{marking:{pattern:"connecting_double",color:"yellow",rotation:0}}
setblock ~-9 ~0 ~-12 avoraroads:mast_base
fill ~-9 ~1 ~-12 ~-9 ~4 ~-12 avoraroads:lamp_post
setblock ~-9 ~5 ~-12 avoraroads:mast_lamp[facing=south]
setblock ~9 ~0 ~-12 avoraroads:mast_base
fill ~9 ~1 ~-12 ~9 ~4 ~-12 avoraroads:lamp_post
setblock ~9 ~5 ~-12 avoraroads:double_mast_lamp[facing=south]
setblock ~-12 ~0 ~-17 avoraroads:steel_bollard
setblock ~-10 ~0 ~-17 avoraroads:safety_bollard
setblock ~-8 ~0 ~-17 avoraroads:stone_bollard
setblock ~-6 ~0 ~-17 avoraroads:cast_iron_bollard
setblock ~-4 ~0 ~-17 avoraroads:lane_post
setblock ~-2 ~0 ~-17 avoraroads:traffic_cone
setblock ~0 ~0 ~-17 avoraroads:island_beacon[facing=south]
setblock ~2 ~0 ~-17 avoraroads:barricade[facing=south]
setblock ~4 ~0 ~-17 avoraroads:concrete_barrier[facing=south]
setblock ~6 ~0 ~-17 avoraroads:weathered_barrier[facing=south]
setblock ~8 ~0 ~-17 avoraroads:red_water_barrier[facing=south]
setblock ~10 ~0 ~-17 avoraroads:white_water_barrier[facing=south]
setblock ~12 ~0 ~-17 avoraroads:speed_bump[facing=south]
setblock ~-12 ~0 ~-20 avoraroads:concrete_bump[facing=south]
setblock ~-10 ~0 ~-20 avoraroads:yellow_lane_divider[facing=south]
setblock ~-8 ~0 ~-20 avoraroads:white_lane_divider[facing=south]
setblock ~-6 ~0 ~-20 avoraroads:white_road_stud[facing=south]
setblock ~-4 ~0 ~-20 avoraroads:yellow_road_stud[facing=south]
setblock ~-2 ~0 ~-20 avoraroads:red_road_stud[facing=south]
setblock ~0 ~0 ~-20 avoraroads:green_road_stud[facing=south]
setblock ~2 ~0 ~-20 avoraroads:blue_road_stud[facing=south]
setblock ~4 ~0 ~-20 avoraroads:manhole_cover[facing=south]
setblock ~6 ~0 ~-20 avoraroads:storm_drain[facing=south]
setblock ~8 ~0 ~-20 avoraroads:channel_drain[facing=south]
setblock ~10 ~0 ~-20 avoraroads:walkway_grating[facing=south]
fill ~-12 ~0 ~-25 ~-6 ~0 ~-25 avoraroads:railing
fill ~-6 ~0 ~-24 ~-6 ~0 ~-23 avoraroads:railing
fill ~-3 ~0 ~-25 ~3 ~0 ~-25 avoraroads:glass_noise_barrier
fill ~3 ~0 ~-24 ~3 ~0 ~-23 avoraroads:glass_noise_barrier
fill ~6 ~0 ~-25 ~12 ~0 ~-25 avoraroads:noise_barrier
fill ~12 ~0 ~-24 ~12 ~0 ~-23 avoraroads:noise_barrier
# covers and drains take on the ground below and sink onto thin roads
fill ~-14 ~-1 ~-22 ~-9 ~-1 ~-22 avoraroads:red_asphalt
setblock ~-13 ~0 ~-22 avoraroads:manhole_cover[facing=south]
setblock ~-12 ~0 ~-22 avoraroads:storm_drain[facing=south]
setblock ~-11 ~0 ~-22 avoraroads:channel_drain[facing=south]
setblock ~-10 ~0 ~-22 avoraroads:traffic_cone
fill ~-7 ~-1 ~-22 ~-2 ~-1 ~-22 avoraroads:red_asphalt[height=8]
setblock ~-6 ~0 ~-22 avoraroads:manhole_cover[facing=south]
setblock ~-5 ~0 ~-22 avoraroads:storm_drain[facing=south]
setblock ~-4 ~0 ~-22 avoraroads:channel_drain[facing=south]
setblock ~-3 ~0 ~-22 avoraroads:traffic_cone
fill ~0 ~-1 ~-22 ~5 ~-1 ~-22 stone_bricks
setblock ~1 ~0 ~-22 avoraroads:manhole_cover[facing=south]
setblock ~2 ~0 ~-22 avoraroads:storm_drain[facing=south]
setblock ~3 ~0 ~-22 avoraroads:channel_drain[facing=south]
setblock ~4 ~0 ~-22 avoraroads:traffic_cone
fill ~7 ~-1 ~-22 ~12 ~-1 ~-22 grass_block
setblock ~8 ~0 ~-22 avoraroads:manhole_cover[facing=south]
setblock ~9 ~0 ~-22 avoraroads:storm_drain[facing=south]
setblock ~10 ~0 ~-22 avoraroads:channel_drain[facing=south]
setblock ~11 ~0 ~-22 avoraroads:traffic_cone
