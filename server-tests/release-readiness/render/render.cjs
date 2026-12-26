#!/usr/bin/env node
/*
 * render.cjs - draws the text a Minecraft client is sent the way the game lays it out.
 *
 *   node render.cjs <input.json> <output-dir>
 *
 * Input:
 *   {
 *     "items": [ {
 *        "label": "shown in index.html and report.json",
 *        "name": T,                  custom name; leave out or "" for none
 *        "material": "Diamond Axe",  shown when there is no custom name
 *        "lore": [T, ...],
 *        "enchantments": ["Unbreaking I", ...],   optional, strings or T
 *        "attributes": [T, ...],                  optional, appended below the lore as given
 *        "rarity": "common"|"uncommon"|"rare"|"epic"   optional, default common
 *     } ],
 *     "chat": [T, ...], "actionbar": [T, ...], "bossbar": [T, ...],
 *     "bossbarColor": "white"        optional: pink blue red green yellow purple white
 *   }
 *   T is a string with legacy section-sign codes (what Bukkit's getDisplayName()/getLore()
 *   return, including the section-x hex form), or a JSON text component: an object
 *   {text, color, bold, italic, underlined, strikethrough, obfuscated, extra}, or an array.
 *
 * Source for every constant below: the official Minecraft 26.2 client jar (unobfuscated),
 * downloaded from piston-meta.mojang.com and read with javap, plus its font and GUI assets.
 *   colours            net.minecraft.network.chat.TextColor
 *   shadow             Font$PreparedTextBuilder: ARGB.scaleRGB(colour, 0.25); GlyphInfo offsets
 *   tooltip            GuiGraphicsExtractor.tooltip, ClientTextTooltip (10 px), TooltipRenderUtil,
 *                      textures/gui/sprites/tooltip/{background,frame}.png (+ .mcmeta)
 *   name/lore/ench     ItemStack.getStyledHoverName, ItemLore.LORE_STYLE, Enchantment.getFullname
 *   glyph advances     assets/minecraft/font/include/{space,default,unifont}.json;
 *                      BitmapProvider (int(0.5 + ink width * scale) + 1, bold +1) over
 *                      ascii.png, accented.png, nonlatin_european.png; UnihexProvider
 *                      (ink width / 2 + 1, bold +0.5, shadow 0.5)
 *   chat               ChatComponent (width 320, line height 9), ComponentRenderUtils (indent)
 *   action/boss bar    Hud.extractOverlayMessage, BossHealthOverlay
 * Only measurements are copied here: no game texture or font file is part of this tool.
 * Glyph shapes come from the installed GNU Unifont (see README.md for what is approximate).
 */
'use strict';
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const COLORS = {
  black: '#000000', dark_blue: '#0000aa', dark_green: '#00aa00', dark_aqua: '#00aaaa',
  dark_red: '#aa0000', dark_purple: '#aa00aa', gold: '#ffaa00', gray: '#aaaaaa',
  dark_gray: '#555555', blue: '#5555ff', green: '#55ff55', aqua: '#55ffff',
  red: '#ff5555', light_purple: '#ff55ff', yellow: '#ffff55', white: '#ffffff',
};
const CODES = '0123456789abcdef';
const CODE_COLORS = Object.values(COLORS);
const FORMATS = { k: 'obfuscated', l: 'bold', m: 'strikethrough', n: 'underlined', o: 'italic' };
const RARITY = { common: 'white', uncommon: 'yellow', rare: 'aqua', epic: 'light_purple' };

// Advances of the bitmap-font glyphs, in GUI pixels. ASCII 32..126 first (space comes from space.json).
const ASCII = '42466662444626266666666666225656766666666466666666666666666464663666665662653666666646666664247';
// Non-ASCII glyphs of the three bitmap sheets: advance -> hex code point ranges.
const BITMAP = {
  2: 'a1 a6 b7 131 1c0 1c3 2bb 2cc 2d9 37e 387 456 5c3 5d5 5d9 5df 16c1 16cc 16e7 16ec 1d09 1ecb 204f 2071 23fd 2e35 2e41 fb1d 10339',
  3: 'b4 ec-ed 12f 13a 13c 269 26d 327 3af 3b9 559-55b 55d 56c 5f3 16eb 16f5 1d85 1d96 1e37 1f31 1f77 2018-201a 2022 2032 2035 207d-207e 208d-208e a781 fb4b',
  4: 'a8 ad b9 cc-cf ee-ef 12a-12b 12e 130 13e 140 163 167 17f 196-197 19a 1ab 1ad 1c1 1cf-1d0 21b 234 268 26a 287-288 399 3aa 3ca 406-407 457 4c0 55c 55e 5c6 5d6 5e0 5f0-5f2 10fb-10fc 16a8 16ad-16ae 16b2 16bd 16bf 16c2 16c6 16ca 16cd 16d0 16d3 16d9-16da 1e2e-1e2f 1e39 1e3b 1e3d 1e6b 1e6d 1e6f 1e71 1e97 1e9b 1ec8-1eca 1f30 1f76 1fd1-1fd3 1fd9 2010-2011 2039-203a 203c 204e 2051-2052 207a-207c 2081 208a-208c 2225 22c6 23f4-23f5 23f8 25d8 25e6 2640 2669 266d-266e fb1f fb35',
  5: 'aa b0 b2-b3 ba 128-129 12c-12d 133 137-138 142 165 199 1e9 20a-20b 236 25f 26c 29e 3ba 433 43a 453 45c 495 4c4 4f7 53c 552 567 582 5d2 5f4 10ef 16a0-16a1 16a6-16a7 16a9-16ab 16b1 16b3-16b5 16b9 16c8 16d1-16d2 16d4-16d5 16db 16e9 16f4 1d82 1e1f 1e2c-1e2d 1e31 1e33 1e35 1e9c-1e9d 1efd 1f36-1f37 1fd0 1fd6-1fd8 201c-201e 2033 2036 204a 2070 2074-2079 207f-2080 2082-2089 2201 2321 258c 25cf a75b fb3b',
  6: 'a2-a3 a5 a7 ac af b1 b5 bf-c5 c7-cb d1-e5 e7-eb f0-10e 112-125 132 134-136 139 13b 13d 13f 143-148 14a-151 154-162 164 166 168-17e 182-183 186 18b-190 192 194 198 19b-19c 19e-19f 1a5-1aa 1ae 1b1-1b2 1b5-1bf 1c2 1cd-1ce 1d1-1e1 1e6-1e8 1ea-1f0 1f4-1f5 1f7-1fb 1fe-209 20c-21a 21c-220 222-233 237 23a-23c 23e-242 245-246 250-255 258-259 25b-25c 25e 261-267 26b 26e-271 274-275 278-27a 27c-283 285 28a-28f 291-29a 29c-29d 29f 2a1-2a2 2ac-2ad 38a 390-398 39a-3a1 3a3-3a9 3ab-3ae 3b0-3b8 3bb-3c2 3c4-3c8 3cb-3cd 3db 400-401 403-405 408 40c-413 415 417-423 425 427 42c-42d 42f-432 435-439 43b-448 44c-44d 44f-451 454-455 458 45d-45f 472-473 48e-491 493-494 498-499 49b-49d 49f 4a1 4aa-4b1 4b8-4bb 4c2-4c3 4c7-4c8 4cb-4cc 4d0-4d3 4d6-4db 4dd-4f6 4fb-500 50c-50d 510-513 51a-51f 531-532 535-538 53b 53e-541 543 545-54b 54d-551 553-556 55f-562 565 568-569 56b 56e-571 573 575 577-57d 580-581 585-586 58a 58f 5be 5d0-5d1 5d3-5d4 5d7-5d8 5da-5de 5e1-5ea 7c8 10a0 10a3-10a4 10a8-10a9 10ac 10b1-10b2 10b4-10ba 10bc-10bf 10c1-10c4 10c7 10cd 10d0-10d9 10db-10ee 10f0 10f2-10fa 10fd-10ff 15e1 15fa 1614 16a2-16a5 16ac 16af-16b0 16b6-16b8 16ba-16bc 16be 16c0 16c4-16c5 16c7 16c9 16cb 16ce-16cf 16d6-16d8 16dc-16de 16e1 16e3-16e6 16e8 16ed-16f2 16f6-16f8 1d00 1d04-1d05 1d07 1d0a-1d0b 1d0d 1d0f 1d18 1d1a-1d1c 1d20-1d22 1d6e 1d75-1d77 1d80 1d84 1d88-1d8c 1d94 1d98 1d9a 1e00-1e1e 1e20-1e2b 1e30 1e32 1e34 1e36 1e38 1e3a 1e3c 1e3e-1e6a 1e6c 1e6e 1e70 1e72-1e96 1e98-1e9a 1e9e-1ec7 1ecc-1ed9 1ee4-1ee7 1ef2-1ef9 1efc 1efe 1f00-1f04 1f06-1f07 1f10-1f15 1f20-1f27 1f32-1f35 1f40-1f45 1f50-1f57 1f70-1f75 1f78-1f7b 1f80-1f87 1f90-1f97 1fb0-1fb4 1fb6-1fb9 1fbc 1fc2-1fc4 1fc6-1fc7 1fcc 1fe0-1fe9 1ffc 2020-2021 203d 20a0-20a2 20a4-20a5 20ae 20b0 20b2 20b5-20b6 20b8-20b9 20bc 20bf 2132 2141 2144 214b 2191 2193 2202-2204 2208-2209 220b-220c 2211-2213 2219 2227-2229 222b 222e 2234-2235 2260 2264-2265 2282-2287 22a2 22a4-22a5 22a8 22bb-22bd 22c3 23cf 23f6-23f7 23f9-23fa 2502 2510 2518 2524 2555 255b 2561 25a0-25a1 25b2-25b3 25bc-25bd 25c6-25c7 25cb 2630-2637 2639-263a 2642 2660-2667 266a 266f 26a1 26a5 2763 27d8 295d 2c66 2c6d 2c6f 2c7e-2c7f 2d00 2d03-2d05 2d07-2d0d 2d10-2d1c 2d1e-2d25 2e18 2e2e 2e38 2e4b 3012 3125 a682-a683 a686-a687 a68c-a68d a68f-a691 a694-a695 a726-a727 a730-a731 a73e-a73f a75a a760-a761 a779 a780 a794 a7a9 a7af-a7b0 a7c4 ab50-ab51 fb01 fb05 fb2b fb2e-fb2f fb31 fb44 fb4a fb4c fb4e ff0b 10330-10338 1033a-1034a',
  7: 'ab b6 bb d0 110-111 127 141 180 184-185 187-189 191 193 19d 1ac 1b3 1e4-1e5 23d 243 247-24d 256-257 260 272-273 27b 284 286 290 29b 2a0 2ae 3c3 3d4 40a-40b 414 426 42a 434 449-44b 452 45a-45b 462-463 474-477 48a-48d 492 497 49a 49e 4a0 4a2-4a5 4a8-4a9 4b2-4b3 4b5-4b7 4c5-4c6 4c9-4ca 4cd-4ce 4f9-4fa 506-507 50e-50f 524-529 52c-52f 533-534 539-53a 53d 542 544 54c 563-564 566 56a 56d 572 574 576 57e 584 587-588 10ab 10af 10f1 16c3 16df 1d81 1d83 1d86-1d87 1d8d-1d93 1d95 1d97 1d99 1efb 1eff 1f05 1f38 1f3e-1f3f 1fda-1fdb 2013 2034 2037 204b 20a3 20ab-20ad 20ba 20bd-20be 215f 21f5 221a 221d 2248 2261-2262 23e9-23ea 23ef 25b6-25b7 25c0-25c1 26c4 2714 2718 274c 2c65 2d01-2d02 2d06 2d0e-2d0f 2d1d a680-a681 a688-a68b a68e a692-a693 a697 a729 a795 a7a8 a7c6 fb02 1f525 1fa93',
  8: 'a4 a9 ae bc-be 10f 126 149 181 18a 1a0-1a4 1af-1b0 1b4 1c9 221 235 244 24e-24f 25a 25d 277 289 2a7 2aa-2ab 2af 386 388-389 38c 38e-38f 3c9 3ce 402 409 416 424 428 42b 42e 44e 459 4b4 4bc-4bf 4c1 4dc 4f8 504-505 57f 583 10a1-10a2 10a5-10a7 10aa 10ad-10ae 10b0 10b3 10bb 10c0 10c5 10da 16e0 16e2 16ea 16f3 1d6c-1d6d 1d6f-1d74 1eda-1ee3 1ee8-1ef1 1efa 1f3b 1f3d 1f60-1f67 1f7c-1f7d 1fa0-1fa7 1ff2-1ff4 1ff6-1ff7 2026 2030 203b 2042 2048-2049 20a6 20a9-20aa 20b1 20b3-20b4 20b7 20bb 2117 2159-215a 2190 2192 21c4 2200 2205 221b-221c 221e 2254 2300 2302 2318 231a-231b 2320 23ed-23ee 23f3 23fb-23fc 2551 2556-2557 255c-255d 2562-2563 2591 25ce 2602-2606 2608 2614 2620 263b 266b-266c 2680-2685 2690-2691 2693-2694 2697 26e8 2702 2709 270e 2744 2764 29c8 2b50 2b58 2bea-2beb 2c62 2c71 a728 fb00 fffd 1f514 1f6e1 1f9ea 1faa3',
  9: '195 1f6 2a6 2a8 429 496 4a6-4a7 502-503 508-50b 514-517 520-523 1d7a 1f08-1f09 1f0e-1f0f 1f18-1f19 1f28-1f29 1f2e-1f2f 1f3a 1f3c 1f48-1f49 1f59 1f5f 1f68-1f69 1f6e 1f88-1f89 1f8e-1f8f 1f98-1f99 1f9e-1f9f 1fa8-1fa9 1fae 1fba-1fbb 1fc8-1fcb 1fea-1fec 1ff8-1ffb 2014 2031 2057 2122 2150-2151 2153-2157 215b-215e 2189 2194 21cf 21d2 21d4 2500 250c 2514 251c 252c 2534 253c 2550 2552-2554 2558-255a 255e-2560 2564-256c 2580 2584 2588 2590 2592-2593 2600-2601 263d 26c8 26cf a685 a696 a739 a73b a73d fb03 1f30a 1f327 1f356 1f3a3 1f3f9 1f531 1f5e1',
  10: 'c6 e6 152-153 1c4-1c8 1ca-1cc 1e2-1e3 1f1-1f3 1fc-1fd 238-239 276 2a3-2a5 2a9 3d3 4d4-4d5 518-519 52a-52b 1d02 1d14 1d6b 1f0a-1f0d 1f1a-1f1d 1f2a-1f2d 1f39 1f4a-1f4d 1f5b 1f5d 1f6a-1f6d 1f6f 1f8a-1f8d 1f9a-1f9d 1faa-1fad 1faf 2047 20a7-20a8 20af 2116 2139 2152 2158 2460-2473 24b6-24ea 2610-2612 261c 261e 262e-262f 26a0 a684 a732-a738 a73a a73c a74e-a74f ab63 fb04 fb06 fb13-fb17',
};

// Inked widths of the game's own unifont.zip (17.0.01) glyphs for U+2000-U+2BFF without a bitmap glyph.
const UNIHEX_WIDTHS = {
  1: '205e 20d2-20d3 23ae 23b8-23b9 23d0 2506 250a 254e 2575 2577 258f 2595 2999',
  2: '201b 2024 2027 205a 205d 2223 2236 2240 22c5 22ee 239c 239f 23a2 23a5 23aa 2503 2507 250b 254f 2579 257b 257d 257f 258e 2758 2af6',
  3: '2016 2045-2046 20e5-20e6 2160 2170 217c 21be-21bf 21c2-21c3 2307 258d 2772-2773 27ca 27ee-27ef 294f 2951 298b-298c 299a 29d8-29d9 2a3e 2afe-2aff',
  4: '2023 2043 2096 20d8-20da 2129 2218 226c 22a6-22a7 2308-230f 231c-231f 2364 236a 2373 2378 23a7-23a9 23ab-23ad 23b7 250d 2515 251d 256d 2570 2574 2576 2578 257a 2596-2598 259d 25aa-25ab 25ae-25af 25b8-25b9 25c2-25c3 25d6-25d7 25dc-25df 25fd 261d 261f 2621 2757 2759 2768-2769 27e8-27e9 27ec-27ed 2938-2939 2982 2985-298a 298d-2990 2997-2998 2a1f 2a21 2a46-2a49 2ade 2b1d-2b1e 2b4e-2b4f',
  5: '2025 2038 204c-204d 205c 2090-2095 2097 2099-209c 20db 20e8 20eb 214e 2195 219f 21a1 21a5 21a7-21a8 21b0-21b3 21b5 21d1 21d3 21d5 21de-21df 21e1 21e3 21f3 2217 226e-226f 22ba 22c4 22cb-22cc 22d4 22d6-22d7 2303-2306 2329-232a 2337 234b 2351-2352 2358-2359 235b 2362-2363 236e 237f 2396 239b 239d-239e 23a0-23a1 23a3-23a4 23a6 2440-2445 250e-250f 2511-2513 2516-2517 2519-251b 251e-2523 2525-252b 256e-256f 258b 25fe 2607 260c 2613 2625 263f 2641 26ac 26b2 276a-276d 27c2 27c5-27c6 27df 27e6-27e7 2800-28ff 2908-2909 2949 294c-294d 2954-2955 2958-2959 295c 2960-2961 2980 2991-2992 29f5-29f7 2a0d-2a10 2a12-2a13 2a15-2a16 2a19-2a1c 2a1e 2a2f 2a71-2a72 2a91-2a92 2aef-2af1 2b29-2b2b 2b61 2b63 2b65 2b6b 2b6d 2b71 2b73 2be5 2bfc-2bfd 2bff',
  6: '2012 201f 203e-2041 2044 2050 2054 2056 2058-2059 205b 20c0 20d0-20d1 20d4-20d7 20ec-20f0 2104 2107-2108 2113 2118-2119 211e-211f 2124-2125 212a-212b 212d 2135 2137 2142-2143 214a 2161 216c-216e 2171 217d 2181 2183-2184 218a-218b 2196-2199 21a4 21a6 21af 21b8-21bb 21c6-21c7 21c9 21cb-21cc 21d0 21d6-21d9 220a 220d-220e 2215-2216 221f-2222 2224 2226 222a 2231-2233 2237-223d 2241-2247 2249-2253 2255-225f 2263 2266-2269 2270-2277 2279-227d 2280-2281 2288-2294 22a3 22a9 22ab-22b5 22be-22bf 22c2 22c7 22cd 22d0-22d1 22d5 22da-22df 22e2-22ed 22f4 22f7-22f8 22fc 22fe 2310 2319 2322-2323 2328 2368-2369 236d 2371-2372 2374 2376-2377 237a 23b0-23b1 23be-23bf 23cb-23cc 23e8 2422-2424 2426 2446 258a 25b4-25b5 25ba-25bb 25be-25bf 25c4-25c5 25ca 25e7-25ea 25ed-25ee 25f0-25f3 25fb-25fc 2627 263e 2643-2644 2647 2652-2653 2658-2659 265e-265f 26b3 26b7-26b8 276e-276f 2774-2775 27c0 27d3-27d4 27ea-27eb 2981 2983-2984 299b-299c 299f-29a0 29a2-29a7 29e1 2a0b 2a11 2a29-2a2c 2a30-2a32 2a3c-2a3d 2a40 2a42-2a43 2a6a-2a6d 2a6f-2a70 2a73 2a77 2a8b-2a8c 2a8f-2a90 2a93-2a94 2abf-2acc 2ad3-2ad6 2aee 2b2e-2b2f 2bc9 2bdd',
  7: '2055 2098 20dc 2100-2103 2105-2106 2109 210c-210f 2115 211a 211d 2126-2128 212e-212f 2136 2138 213e 2148 2162-2164 2168-216b 216f 2172-2176 2178-217b 217e-2180 2185-2186 219a-219b 21a2-21a3 21a9-21ac 21bc-21bd 21c0-21c1 21cd 21da-21db 21e0 21e4-21e5 21e7 21e9-21f2 2206-2207 220f-2210 2214 222c 222f 223e-223f 2278 227e-227f 2295-22a1 22aa 22b9 22c0-22c1 22c8-22ca 22ce-22cf 22d2-22d3 22e0-22e1 2301 2311-2314 2324-2325 2327 2336 2338-233e 2341-234a 234c-2350 2353-2357 235a 235c-2361 2365-2367 236b-236c 236f-2370 2375 2379 2380 2395 23d1-23d3 23da 2425 2427-2428 2448-2449 2488 2508-2509 254c-254d 2589 25a2-25a9 25ac-25ad 25c8-25c9 25cc-25cd 25d0-25d5 25e0-25e1 25eb-25ec 260d-260f 261a-261b 2626 2628-2629 2638 263c 2645 2648-264b 264d-2650 2654-2657 265a-265d 2670-2671 26a8 26aa-26ab 26b4-26b5 26ba-26bc 26e2 2713 2717 2755 275b-275c 275f 2770-2771 27a7 27b0 27c7 27d1 27e0 2912-2913 297c-297d 299d 29a1 29d1-29d7 29da-29de 29eb-29f3 29f8-29fd 2a14 2a18 2a22-2a26 2a28 2a3f 2a41 2a44-2a45 2a4a-2a4b 2a66-2a67 2a6e 2a7d-2a84 2a87-2a88 2a95-2a9c 2af2 2af4 2af9-2afa 2afc 2b06-2b07 2b0d 2b25-2b28 2b7b 2b7d 2bd2 2bd7 2bdb-2bdc 2be8-2be9 2bf1 2bfe',
  8: '2000-200a 2015 2017 202f 2053 205f 20c1 20e1 20e9 2111 2114 211c 2120-2121 2123 214d 2165-2167 2177 2187 219e 21a0 21ad-21ae 21b4 21b6-21b7 21c5 21c8 21ca 21ce 21dc-21dd 21e2 21e6 21e8 21f6-21f8 21fd-21fe 222d 2230 226a-226b 226d 22ef-22f1 2315 2317 2326 232b 233f-2340 23af 23ba-23bd 2429 2447 244a 2489-2490 2501 2504-2505 252d-2533 2535-253b 253d-254b 2571-2573 257c 257e 2581-2583 2585-2587 2594 2599-259c 259e-259f 25b0-25b1 25d9-25db 25e2-25e5 25f4-25fa 25ff 2609-260b 262a 262d 2646 264c 2651 2668 26b9 26ec 275a 27cb 27cd 2a03 2a17 2a27 2a4c-2a4d 2a85-2a86 2a89-2a8a 2a8d-2a8e 2a9d-2aa0 2af3 2afd 2b31 2b5e-2b5f 2bac-2baf',
  9: '210a 2130 2147 2149 2182 22f3 22f5-22f6 22f9 22fb 22fd 232c 2385 238f-2392 23e3 23eb-23ec 241c-2420 2695 26cc 26db 26e3 271d 2753-2754 2762 27d0 27d2 27d9 290a-290b 2963 2965 296e-296f 2976 2978-2979 297b 297e-297f 29b0-29b4 29b6-29bb 29bd 29ce 29e7 29ea 2a04-2a06 2a0a 2a2d-2a2e 2a33-2a35 2a38 2a4e-2a4f 2a51-2a52 2a5e-2a63 2a79-2a7a 2aa1-2aa2 2aa4 2aa6-2aad 2aaf-2aba 2acf-2ad2 2ad9-2add 2adf-2ae0 2ae7-2aeb 2b5c-2b5d 2b76-2b79 2ba4-2ba7 2bb8 2bde 2be2 2bf2',
  10: '213d 2140 2145-2146 22ff 237e 2408 26a4 27c3-27c4 2936-2937 2a1d 2a20 2a57-2a58 2a7b-2a7c 2ae2 2ae4 2aec-2aed 2b12-2b19 2b4d 2b5a 2b66-2b69 2b7f 2b81 2b83 2bd9 2be1',
  11: '20ea 210b 2110 212c 2134 213a 213c 213f 21f9 22f2 22fa 2388 23c0 23c3 23c6 23f0-23f2 23fe 2409-240f 2419 2616-2617 262b-262c 2698 26a2-26a3 26a6 26ad-26ae 26b1 26c9-26cb 26ce 26d0 26dd 26eb 26ed 26ef 26f8 26fb 2715 2795 2798 279a 27b4 27b6-27b7 27b9 27c1 27ce-27cf 27f0-27f1 2940-2941 2993-2996 29b5 29bc 29be-29c1 29c4-29c7 29cf-29d0 29e2 2a00-2a02 2a09 2a53-2a54 2a5a-2a5d 2a64-2a65 2a68-2a69 2a74 2aae 2abd-2abe 2ae1 2af5 2af7-2af8 2afb 2b00-2b03 2b08-2b0b 2b1a 2b21-2b22 2b51-2b54 2b5b 2b85 2b87 2bc1 2bcd 2bcf 2bd3-2bd4 2bd6 2bda 2bdf-2be0 2be3-2be4 2be6-2be7 2bed 2bef-2bf0 2bf3 2bf6-2bfa',
  12: '2112 2131 21ff 22b8 2384 238d-238e 2410 2615 267f 2686-2689 269e-269f 26c0-26c1 26c5 26d3 26d5 26d8 2710 274f-2752 2766 27cc 27d5-27d6 27dc 27f2-27f3 2923-2926 292b-292c 293a-293f 29ac-29af 29c3 29c9 29e0 2a36 2a55-2a56 2a78 2aa3 2ae3 2ae5-2ae6 2b1f-2b20 2b6e-2b6f 2b88 2b8a 2b8d 2b8f 2bba-2bbd 2bc2 2bc7-2bc8 2bd8',
  13: '20e4 20e7 211b 214c 214f 2188 21fc 22d8-22d9 232e 237d 2381-2383 2389-238b 2393 2397-2398 239a 23cd 23e2 23e5-23e6 2402-2403 2406 2411-2414 2417-2418 24a4-24a5 24a7 24f0-24f2 25ef 2618-2619 2624 267e 268a-268f 2699 26af 26b6 26bd-26bf 26d1-26d2 26d4 26de 26e4-26e7 26ea 26ee 26f2 26f7 26f9 26fc 26ff 270a 271e-2721 2736 274d-274e 2756 2765 2767 2796-2797 27da-27db 27e1 2904 2921-2922 2928 292a 292d-2930 295a-295b 295e-295f 299e 29a8-29ab 29c2 29ca-29cb 29e8-29e9 29fe-29ff 2a39-2a3b 2a50 2a59 2aa5 2ad7-2ad8 2b05 2b24 2b55-2b57 2b59 2b89 2b8b-2b8c 2b8e 2b95-2b9f 2bb9 2bbe-2bc0 2bc3 2bc5-2bc6 2bca-2bcb 2bd0-2bd1 2bd5 2bf4-2bf5',
  14: '2065 2072-2073 208f 209d-209f 20c2-20cf 20de 20e2-20e3 20f1-20ff 213b 218c-218f 219c-219d 22b6-22b7 232f 2332-2334 237b-237c 2386-2387 238c 2394 23b2-23b6 23ce 23d6-23d9 23e0-23e1 23e4 23ff-2401 2404-2405 2407 2415-2416 241a-241b 2421 242a-243f 244b-245f 2474-247c 2491-249a 249c-24a3 24a6 24a9-24b1 24b3-24b5 26a9 26b0 26c2-26c3 26c6 26d6 26da 26df-26e1 26f0-26f1 26f4-26f6 26fa 26fd-26fe 2700 2705 270b 2728 2747 2761 27a2-27a4 27a9-27aa 27b2 27b5 27c8-27c9 27d7 27dd-27de 27f7 27fa-27fe 2905-2907 2910 2914-291c 291f-2920 2927 2929 2931-2932 2934-2935 2942-2944 294a-294b 294e 2950 2962 2964 2966-296d 2970 2977 297a 29df 29e3-29e6 29f4 2a07-2a08 2a0c 2a75-2a76 2abb-2abc 2acd-2ace 2b04 2b0c 2b1b-2b1c 2b23 2b36-2b37 2b39-2b3d 2b43-2b44 2b60 2b62 2b6a 2b6c 2b70 2b72 2b74-2b75 2b7a 2b7c 2b7e 2b80 2b82 2b84 2b86 2b90-2b93 2ba0-2ba3 2bb0-2bb7 2bec 2bee',
  15: '20dd 20df-20e0 21f4 21fa-21fb 2316 232d 2335 2399 23d4-23d5 23de-23df 23e7 249b 24a8 24b2 24eb-24ef 24f3-24f4 24ff 2623 2673-267a 2696 269a 269c-269d 26a7 26cd 26d9 26e9 26f3 2701 2703-2704 2706-2708 270c-270d 270f 2711-2712 2716 2719-271c 2722-2724 2726-2727 2729-272f 2731-2735 2737-2743 2745-2746 2748-274b 275d-275e 2760 2776-2794 2799 279b-27a1 27a5-27a6 27a8 27ab-27ae 27b3 27b8 27ba-27be 27e2-27e5 27f4-27f6 27f8-27f9 27ff 2900-2903 290c-290f 2911 291d-291e 2933 2945 2947-2948 2952-2953 2956-2957 2971-2975 29cc-29cd 2b0e-2b11 2b2c-2b2d 2b30 2b32-2b35 2b38 2b3e-2b42 2b45-2b4c 2b64 2ba8-2bab 2bc4 2bcc 2bce 2bfb',
  16: '200b 200d-200f 2028-202e 2060-2064 2066-206f 2133 2330-2331 23c1-23c2 23c4-23c5 23c7-23ca 23db-23dd 247d-2487 24f5-24fe 2622 2672 267b-267d 2692 269b 26c7 26d7 26dc 2725 2730 27af 27b1 27bf 2946 2a37 2b94',
};

function expand(table, into) {
  for (const [value, ranges] of Object.entries(table)) {
    for (const r of ranges.split(' ')) {
      const [a, b = a] = r.split('-').map((h) => parseInt(h, 16));
      for (let c = a; c <= b; c++) into.set(c, Number(value));
    }
  }
  return into;
}

const gameUnihexWidth = expand(UNIHEX_WIDTHS, new Map());
const bitmapAdvance = expand(BITMAP, new Map());
for (let i = 0; i < ASCII.length; i++) bitmapAdvance.set(32 + i, Number(ASCII[i]));
bitmapAdvance.set(0x200c, 0);

const FONT_FILES = {
  Uni: '/usr/share/fonts/opentype/unifont/unifont.otf',
  UniUpper: '/usr/share/fonts/opentype/unifont/unifont_upper.otf',
};

// ---------- text ----------

/** Applies legacy codes in `text` over `base`. `bukkit`: the string is converted by Bukkit. */
function legacy(text, base, bukkit, out) {
  let style = { ...base };
  const plain = { bold: false, italic: false, underlined: false, strikethrough: false, obfuscated: false };
  const chars = Array.from(String(text));
  for (let i = 0; i < chars.length; i++) {
    if (chars[i] !== '\u00a7' || i + 1 >= chars.length) {
      out.push({ ch: chars[i], ...style });
      continue;
    }
    const code = chars[++i].toLowerCase();
    if (code === 'x') {
      const hex = [2, 4, 6, 8, 10, 12].map((k) => chars[i + k]).join('');
      if (/^[0-9a-f]{6}$/i.test(hex)) {
        style = { ...base, ...plain, color: '#' + hex.toLowerCase(), explicit: true };
        i += 12;
      }
    } else if (CODES.includes(code)) {
      style = { ...base, ...plain, color: CODE_COLORS[CODES.indexOf(code)], explicit: true };
    } else if (FORMATS[code]) {
      style = { ...style, [FORMATS[code]]: true };
    } else if (code === 'r') {
      style = bukkit ? { ...base, ...plain } : { ...base };
    }
  }
  return out;
}

/** Turns T into a list of styled characters. `base` is the style the game merges underneath. */
function parse(t, base, warn, out = [], top = true) {
  if (t === null || t === undefined) return out;
  if (typeof t !== 'object') return legacy(t, base, top, out);
  if (Array.isArray(t)) {
    if (!t.length) return out;
    const [first, ...rest] = t;
    const head = typeof first === 'object' && !Array.isArray(first) ? first : { text: String(first) };
    return parse({ ...head, extra: [...(head.extra || []), ...rest] }, base, warn, out, false);
  }
  const style = { ...base };
  if (t.color !== undefined) {
    const named = COLORS[t.color];
    if (named || /^#[0-9a-f]{6}$/i.test(t.color)) {
      style.color = (named || t.color).toLowerCase();
      style.explicit = true;
    } else warn(`unknown colour "${t.color}"`);
  }
  for (const f of Object.values(FORMATS)) if (t[f] !== undefined) style[f] = !!t[f] && t[f] !== 'false';
  let text = t.text !== undefined ? t.text : t[''];
  if (text === undefined && (t.translate || t.keybind || t.selector || t.score)) {
    text = t.fallback || t.translate || t.keybind || t.selector || '?';
    warn(`component "${text}" needs the client's language data; its key is shown instead`);
  }
  if (text !== undefined) legacy(text, style, false, out);
  for (const e of t.extra || []) parse(e, style, warn, out, false);
  return out;
}

const baseStyle = (color, italic) => ({
  color, italic, bold: false, underlined: false, strikethrough: false, obfuscated: false, explicit: false,
});

// ---------- measuring ----------

let unihex = new Map(); // code point -> {width, px}: inked pixels of the GNU Unifont glyph, read in the browser

async function measureUnihex(page, codepoints) {
  const found = await page.evaluate((cps) => cps.map((cp) => {
    const c = document.createElement('canvas');
    c.width = 64; c.height = 16;
    const g = c.getContext('2d', { willReadFrequently: true });
    g.font = `16px ${cp > 0xffff ? 'UniUpper' : 'Uni'}`;
    g.textBaseline = 'alphabetic';
    const s = String.fromCodePoint(cp);
    g.fillText(s, 24, 14); // room for combining marks, which sit left of the pen
    const d = g.getImageData(0, 0, 64, 16).data;
    const px = [];
    for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) if (d[(y * 64 + x) * 4 + 3] > 127) px.push([x, y]);
    const cell = Math.round(g.measureText(s).width);
    if (!px.length) return [cp, { width: cell, px: [] }];
    const left = Math.min(...px.map((p) => p[0]));
    const right = Math.max(...px.map((p) => p[0]));
    return [cp, { width: right - left + 1, px: px.map(([x, y]) => [x - left, y]) }];
  }), codepoints);
  unihex = new Map(found);
  for (const [cp, u] of unihex) if (gameUnihexWidth.has(cp)) u.width = gameUnihexWidth.get(cp);
}

function glyph(c) {
  const cp = c.ch.codePointAt(0);
  if (bitmapAdvance.has(cp)) {
    return { cp, source: 'bitmap', advance: bitmapAdvance.get(cp) + (c.bold ? 1 : 0), shadow: 1, boldShift: 1 };
  }
  const u = unihex.get(cp);
  return { cp, source: 'unihex', advance: u.width / 2 + 1 + (c.bold ? 0.5 : 0), shadow: 0.5, boldShift: 0.5 };
}

const advanceOf = (line) => line.reduce((n, c) => n + glyph(c).advance, 0);
const widthOf = (line) => Math.ceil(advanceOf(line));
const textOf = (line) => line.map((c) => c.ch).join('');

function splitNewlines(line) {
  const lines = [[]];
  for (const c of line) {
    if (c.ch === '\n') lines.push([]);
    else lines[lines.length - 1].push(c);
  }
  return lines;
}

/** Chat wrapping: break at the last space that fits, else mid-word; continuations get one space. */
function wrap(line, max) {
  const out = [];
  for (let rest of splitNewlines(line)) {
    let first = true;
    for (;;) {
      let w = 0; let i = 0; let space = -1;
      for (; i < rest.length; i++) {
        w += glyph(rest[i]).advance;
        if (rest[i].ch === ' ') space = i;
        if (w > max && i > 0) break;
      }
      const done = i >= rest.length;
      const cut = done ? rest.length : (space > 0 ? space : i);
      const part = rest.slice(0, cut);
      out.push(first ? part : [{ ...baseStyle('#ffffff', false), ch: ' ' }, ...part]);
      if (done) break;
      rest = rest.slice(rest[cut].ch === ' ' ? cut + 1 : cut);
      first = false;
    }
  }
  return out;
}

const flagsOf = (line) => {
  const seen = line.filter((c) => c.ch.trim());
  const flags = ['italic', 'bold', 'underlined', 'strikethrough', 'obfuscated'].filter((f) => seen.some((c) => c[f]));
  if (seen.some((c) => !c.explicit)) flags.push('unstyled-colour');
  return flags;
};

// ---------- drawing (runs in the page) ----------

/** Draws one picture. Coordinates are GUI pixels; each is 3 CSS px, 6 device px at scale factor 2. */
function paint({ w, h, shapes, unihexData }) {
  const uni = new Map(unihexData);
  const canvas = document.createElement('canvas');
  canvas.width = w * 6; canvas.height = h * 6;
  canvas.style.width = `${w * 3}px`; canvas.style.height = `${h * 3}px`;
  canvas.style.display = 'block';
  document.body.replaceChildren(canvas);
  const g = canvas.getContext('2d');
  g.scale(6, 6);

  const rect = (x, y, rw, rh, fill) => { g.fillStyle = fill; g.fillRect(x, y, rw, rh); };

  function draw(c, x, y, color) {
    g.save();
    g.fillStyle = color;
    if (c.italic) g.transform(1, 0, -0.25, 1, 1 + 0.25 * y, 0);
    const src = uni.get(c.drawCp);
    for (const dx of c.bold ? [0, c.boldShift] : [0]) {
      if (c.source === 'unihex') {
        // The game's own rule for these: the glyph's inked columns at half size.
        for (const [px, py] of src.px) g.fillRect(x + dx + px / 2, y + py / 2, 0.5, 0.5);
      } else {
        // Stand-in shape: the Unifont glyph squeezed into the vanilla glyph's cell
        // (advance - 1 wide, ten Unifont rows to the seven-pixel cap height).
        const cell = c.advance - (c.bold ? 1 : 0) - 1;
        if (cell <= 0 || !src.px.length) continue;
        const sx = Math.min(1, cell / src.width);
        const left = x + dx + (cell - src.width * sx) / 2;
        // In a one or two pixel cell (i l . : ') fill whole columns, or the strokes come out faint.
        for (const [px, py] of src.px) {
          const gx = cell <= 2 ? x + dx + Math.floor(px * sx) : left + px * sx;
          g.fillRect(gx, y + 7 - (14 - py) * 0.7, cell <= 2 ? 1 : sx, 0.7);
        }
      }
    }
    g.restore();
  }

  function text(line, x0, y) {
    // Shadow pass first, then the glyphs, as the game layers them.
    for (const isShadow of [true, false]) {
      let x = x0;
      for (const c of line) {
        const n = parseInt(c.color.slice(1), 16);
        const q = (v) => Math.floor(v * 0.25);
        const color = isShadow ? `rgb(${q(n >> 16)},${q((n >> 8) & 255)},${q(n & 255)})` : c.color;
        const o = isShadow ? c.shadow : 0;
        draw(c, x + o, y + o, color);
        if (c.strikethrough) rect(x - 1 + o, y + 3.5 + o, c.advance + 1, 1, color);
        if (c.underlined) rect(x - 1 + o, y + 8 + o, c.advance + 1, 1, color);
        x += c.advance;
      }
    }
  }

  for (const s of shapes) {
    if (s.type === 'rect') rect(s.x, s.y, s.w, s.h, s.fill);
    else if (s.type === 'vgradient') {
      const grad = g.createLinearGradient(0, s.y, 0, s.y + s.h);
      s.stops.forEach((c, i) => grad.addColorStop(i / (s.stops.length - 1), c));
      rect(s.x, s.y, s.w, s.h, grad);
    } else text(s.line, s.x, s.y);
  }
}

/** Attaches the drawing data to each character of a line. */
function toDraw(line) {
  return line.map((c) => {
    const gl = glyph(c);
    let drawCp = gl.cp;
    if (c.obfuscated && c.ch !== ' ') {
      // The game swaps in random glyphs of the same width; a fixed pick keeps output repeatable.
      const same = [];
      for (let k = 33; k < 127; k++) if (bitmapAdvance.get(k) + (c.bold ? 1 : 0) === gl.advance) same.push(k);
      if (same.length && gl.source === 'bitmap') drawCp = same[(gl.cp * 7 + 3) % same.length];
    }
    return { ...c, ...gl, drawCp };
  });
}

function backdrop(w, h) {
  return { type: 'vgradient', x: 0, y: 0, w, h, stops: ['#5b6470', '#454b52'] };
}

function tooltipPicture(lines) {
  const w = Math.max(0, ...lines.map(widthOf));
  const h = (lines.length === 1 ? -2 : 0) + 10 * lines.length;
  const m = 8; // room around the box
  const x = m + 4; const y = m + 4;
  const bg = 'rgba(16,0,16,0.941)'; // #100010 at alpha 0xf0
  const top = 'rgba(80,0,255,0.314)'; const bottom = 'rgba(40,0,127,0.314)'; // alpha 0x50
  const W = w + 8 + 2 * m; const H = h + 8 + 2 * m;
  const shapes = [
    backdrop(W, H),
    { type: 'rect', x: x - 3, y: y - 4, w: w + 6, h: 1, fill: bg },
    { type: 'rect', x: x - 4, y: y - 3, w: w + 8, h: h + 6, fill: bg },
    { type: 'rect', x: x - 3, y: y + h + 3, w: w + 6, h: 1, fill: bg },
    { type: 'rect', x: x - 2, y: y - 3, w: w + 4, h: 1, fill: top },
    { type: 'rect', x: x - 2, y: y + h + 2, w: w + 4, h: 1, fill: bottom },
    { type: 'vgradient', x: x - 3, y: y - 2, w: 1, h: h + 4, stops: [top, bottom] },
    { type: 'vgradient', x: x + w + 2, y: y - 2, w: 1, h: h + 4, stops: [top, bottom] },
    ...lines.map((l, i) => ({ type: 'text', line: toDraw(l), x, y: y + 10 * i + (i ? 2 : 0) })),
  ];
  return { w: W, h: H, shapes, contentWidth: w, contentHeight: h };
}

function chatPicture(lines) {
  const inner = Math.max(320, ...lines.map(widthOf));
  const W = inner + 16; const H = lines.length * 9 + 8;
  const shapes = [backdrop(W, H), { type: 'rect', x: 0, y: 4, w: inner + 12, h: lines.length * 9, fill: 'rgba(0,0,0,0.5)' }];
  lines.forEach((l, i) => shapes.push({ type: 'text', line: toDraw(l), x: 4, y: 4 + 9 * i + 1 }));
  return { w: W, h: H, shapes };
}

function actionbarPicture(lines) {
  const W = Math.max(200, ...lines.map((l) => widthOf(l) + 16));
  const H = lines.length * 18 + 6;
  const shapes = [backdrop(W, H)];
  lines.forEach((l, i) => shapes.push({ type: 'text', line: toDraw(l), x: Math.floor(W / 2) - Math.floor(widthOf(l) / 2), y: 8 + 18 * i }));
  return { w: W, h: H, shapes };
}

// background rows and progress rows of the 182x5 boss bar sprites
const BOSS = {
  white: [['262626', '494949', '393939'], ['4a4a4a', 'ececec', 'b9b9b9', '8c8c8c']],
  pink: [['26001e', '490039', '39002c'], ['4a003a', 'ec00b8', 'b90090', '8c006d']],
  blue: [['001e26', '003949', '002c39'], ['003a4a', '00b7ec', '008fb9', '006d8c']],
  red: [['260800', '491000', '390d00'], ['4a1000', 'ec3500', 'b92a00', '8c1f00']],
  green: [['052600', '094900', '073900'], ['0a4a00', '1dec00', '16b900', '128c00']],
  yellow: [['262600', '484900', '383900'], ['4a4a00', 'e9ec00', 'b6b900', '8b8c00']],
  purple: [['130026', '260049', '1e0039'], ['26004a', '7b00ec', '6100b9', '49008c']],
};

function bossbarPicture(lines, color) {
  const W = Math.max(198, ...lines.map((l) => widthOf(l) + 16));
  const H = lines.length * 19 + 8;
  const rows = (BOSS[color] || BOSS.white)[1];
  const shapes = [backdrop(W, H)];
  lines.forEach((l, i) => {
    const top = 3 + 19 * i;
    shapes.push({ type: 'text', line: toDraw(l), x: Math.floor(W / 2) - Math.floor(widthOf(l) / 2), y: top });
    [0, 1, 2, 3, 0].forEach((r, k) => shapes.push({
      type: 'rect', x: Math.floor(W / 2) - 91, y: top + 9 + k, w: 182, h: 1, fill: '#' + rows[r],
    }));
  });
  return { w: W, h: H, shapes };
}

// ---------- screens ----------

/** GUI scales 2-4 at two window sizes; the game lowers a scale that would leave under 320x240. */
function screens() {
  const out = [];
  for (const [pw, ph] of [[1920, 1080], [1280, 720]]) {
    for (const scale of [2, 3, 4]) {
      let used = 1;
      while (used < scale && pw / (used + 1) >= 320 && ph / (used + 1) >= 240) used++;
      out.push({ window: `${pw}x${ph}`, guiScale: scale, effectiveScale: used, width: Math.ceil(pw / used), height: Math.ceil(ph / used) });
    }
  }
  return out;
}

const screenName = (s) => `${s.window} at GUI scale ${s.guiScale}${s.effectiveScale !== s.guiScale ? ` (game uses ${s.effectiveScale})` : ''}`;
const esc = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

async function main() {
  const [inputPath, outDir] = process.argv.slice(2);
  if (!inputPath || !outDir) {
    console.error('usage: node render.cjs <input.json> <output-dir>');
    process.exit(2);
  }
  const input = JSON.parse(fs.readFileSync(inputPath, 'utf8'));
  fs.mkdirSync(outDir, { recursive: true });
  const warnings = [];
  const warnAt = (where) => (message) => warnings.push({ where, message });
  const white = () => baseStyle('#ffffff', false);

  // Parse everything first so that every character to be measured is known.
  const items = (input.items || []).map((item, n) => {
    const label = item.label || `item ${n + 1}`;
    const warn = warnAt(label);
    const enchantments = item.enchantments || [];
    let rarity = item.rarity || 'common';
    if (enchantments.length) rarity = { common: 'rare', uncommon: 'rare', rare: 'epic', epic: 'epic' }[rarity] || rarity;
    const nameColor = COLORS[RARITY[rarity] || 'white'];
    const custom = item.name !== undefined && item.name !== null && item.name !== '';
    const lines = [];
    const add = (kind, parsed) => splitNewlines(parsed).forEach((chars) => lines.push({ kind, chars }));
    add('name', parse(custom ? item.name : item.material || 'Item', baseStyle(nameColor, custom), warn));
    for (const e of enchantments) {
      const curse = typeof e === 'string' && /curse of/i.test(e);
      add('enchantment', parse(e, baseStyle(curse ? COLORS.red : COLORS.gray, false), warn));
    }
    for (const l of item.lore || []) add('lore', parse(l, baseStyle(COLORS.dark_purple, true), warn));
    for (const a of item.attributes || []) add('attribute', parse(a, white(), warn));
    return { label, custom, lines };
  });
  const plainList = (key) => (input[key] || []).map((t, i) => parse(t, white(), warnAt(`${key} ${i + 1}`)));
  const chat = plainList('chat');
  const actionbar = plainList('actionbar').flatMap(splitNewlines);
  const bossbar = plainList('bossbar').flatMap(splitNewlines);

  const all = [
    ...items.flatMap((it) => it.lines.map((l) => ({ where: `${it.label}, ${l.kind}`, chars: l.chars }))),
    ...[['chat', chat], ['actionbar', actionbar], ['bossbar', bossbar]]
      .flatMap(([k, ls]) => ls.map((chars, i) => ({ where: `${k} ${i + 1}`, chars }))),
  ];
  const nonAscii = new Map();
  for (const { where, chars } of all) {
    for (const c of chars) {
      const cp = c.ch.codePointAt(0);
      if (cp < 128) continue;
      if (!nonAscii.has(cp)) nonAscii.set(cp, new Set());
      nonAscii.get(cp).add(where);
    }
  }

  const browser = await chromium.launch();
  try {
    const page = await browser.newPage({ deviceScaleFactor: 2, viewport: { width: 1200, height: 800 } });
    const faces = Object.entries(FONT_FILES).filter(([, f]) => fs.existsSync(f));
    for (const [, f] of Object.entries(FONT_FILES)) if (!fs.existsSync(f)) warnAt('fonts')(`${f} is missing`);
    await page.setContent('<!doctype html><meta charset="utf-8"><body style="margin:0"></body>');
    await page.evaluate(async (list) => {
      for (const [name, data] of list) {
        const face = new FontFace(name, Uint8Array.from(atob(data), (c) => c.charCodeAt(0)));
        await face.load();
        document.fonts.add(face);
      }
    }, faces.map(([name, f]) => [name, fs.readFileSync(f).toString('base64')]));

    const needed = new Set();
    for (let cp = 32; cp < 127; cp++) needed.add(cp); // also the obfuscation substitutes
    for (const { chars } of all) for (const c of chars) needed.add(c.ch.codePointAt(0));
    if (!fs.existsSync(FONT_FILES.Uni)) throw new Error(`GNU Unifont is required: ${FONT_FILES.Uni}`);
    await measureUnihex(page, [...needed]);

    const images = [];
    const shoot = async (file, label, picture) => {
      const { w, h, shapes } = picture;
      await page.evaluate(paint, { w, h, shapes, unihexData: [...unihex] });
      await page.locator('canvas').screenshot({ path: path.join(outDir, file) });
      images.push({ file, label, cssWidth: w * 3 });
    };

    const views = screens();
    const tooltips = [];
    for (const [n, item] of items.entries()) {
      const picture = tooltipPicture(item.lines.map((l) => l.chars));
      const slug = item.label.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'item';
      const file = `tooltip-${String(n + 1).padStart(2, '0')}-${slug}.png`;
      await shoot(file, item.label, picture);
      const width = picture.contentWidth; const height = picture.contentHeight;
      const boxWidth = width + 8; const boxHeight = height + 8;
      const fits = views.map((s) => ({ ...s, fits: boxWidth <= s.width && boxHeight <= s.height }));
      const warn = warnAt(item.label);
      if (width > 320) warn(`tooltip text is ${width} GUI px wide, over 320`);
      for (const s of fits) if (!s.fits) warn(`tooltip box ${boxWidth}x${boxHeight} does not fit ${screenName(s)}: screen is ${s.width}x${s.height}`);
      item.lines.forEach((l, i) => {
        const seen = l.chars.filter((c) => c.ch.trim());
        if (l.kind === 'lore' && seen.some((c) => !c.explicit)) {
          warn(`line ${i + 1} has unstyled lore (dark purple${seen.some((c) => !c.explicit && c.italic) ? ' italic' : ''}): "${textOf(l.chars)}"`);
        }
        if (l.kind === 'name' && item.custom && seen.some((c) => c.italic)) warn(`custom name is italic: "${textOf(l.chars)}"`);
      });
      tooltips.push({
        label: item.label, file, width, height, boxWidth, boxHeight, screens: fits,
        lines: item.lines.map((l) => ({ kind: l.kind, text: textOf(l.chars), width: widthOf(l.chars), flags: flagsOf(l.chars) })),
      });
    }

    const report = { units: 'GUI pixels', tooltips, chat: [], actionbar: [], bossbar: [] };
    const describe = (chars) => ({ text: textOf(chars), width: widthOf(chars), flags: flagsOf(chars) });
    if (chat.length) {
      const drawn = [];
      chat.forEach((chars, i) => {
        const wrapped = wrap(chars, 320);
        drawn.push(...wrapped);
        report.chat.push({ ...describe(chars), wrappedLines: wrapped.map(textOf) });
        if (wrapped.length > 1) warnAt(`chat ${i + 1}`)(`${widthOf(chars)} GUI px wraps into ${wrapped.length} lines in the 320 px chat box`);
      });
      await shoot('chat.png', 'Chat', chatPicture(drawn));
    }
    for (const [key, lines, picture, title] of [
      ['actionbar', actionbar, actionbarPicture, 'Action bar'],
      ['bossbar', bossbar, (l) => bossbarPicture(l, input.bossbarColor || 'white'), 'Boss bar'],
    ]) {
      if (!lines.length) continue;
      lines.forEach((chars, i) => {
        report[key].push(describe(chars));
        for (const s of views) {
          if (widthOf(chars) > s.width) warnAt(`${key} ${i + 1}`)(`${widthOf(chars)} GUI px is wider than ${screenName(s)} (${s.width})`);
        }
      });
      await shoot(`${key}.png`, title, picture(lines));
    }

    report.nonAscii = [...nonAscii].sort((a, b) => a[0] - b[0]).map(([cp, where]) => ({
      char: String.fromCodePoint(cp),
      codepoint: 'U+' + cp.toString(16).toUpperCase().padStart(4, '0'),
      font: bitmapAdvance.has(cp) ? 'bitmap' : 'unihex',
      advance: bitmapAdvance.has(cp) ? bitmapAdvance.get(cp) : unihex.get(cp).width / 2 + 1,
      advanceFrom: bitmapAdvance.has(cp) || gameUnihexWidth.has(cp) ? 'game data' : 'installed GNU Unifont',
      where: [...where],
    }));
    for (const e of report.nonAscii) {
      if (e.advanceFrom !== 'game data') warnAt(e.where[0])(`${e.codepoint} ${e.char}: advance measured from the installed Unifont; check that the game has this character`);
    }
    report.warnings = warnings;
    fs.writeFileSync(path.join(outDir, 'report.json'), JSON.stringify(report, null, 2) + '\n');
    fs.writeFileSync(path.join(outDir, 'index.html'), `<!doctype html>
<meta charset="utf-8"><title>Rendered game text</title>
<style>body{background:#1e1e1e;color:#ddd;font:14px sans-serif;margin:24px}img{display:block;max-width:100%;height:auto}figure{margin:0 0 24px}figcaption{margin-bottom:6px}</style>
<h1>Rendered game text</h1>
<p>Layout follows the game; letter shapes are approximate. Numbers are in <a href="report.json" style="color:#8cf">report.json</a>.</p>
${images.map((i) => `<figure><figcaption>${esc(i.label)}</figcaption><img src="${esc(i.file)}" width="${i.cssWidth}" alt="${esc(i.label)}"></figure>`).join('\n')}
<h2>Warnings (${warnings.length})</h2>
<ul>${warnings.map((w) => `<li>${esc(w.where)}: ${esc(w.message)}</li>`).join('')}</ul>
`);
    console.log(`${images.length} pictures, ${warnings.length} warnings -> ${outDir}`);
  } finally {
    await browser.close();
  }
}

main().catch((e) => {
  console.error(e.stack || e);
  process.exit(1);
});
