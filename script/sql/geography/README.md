# Destination geography migration (December 2026)

Owner decisions of 14 Dec 2026: tourist cities and areas sit at level 3 next to provinces, with a
type and an "In province" link (no 4th level); all 247 countries; Hong Kong, Macau and Taiwan only
under China; continent placement fixed with website redirects; country and continent English names
are not renamed; rows are hidden (status 0), never deleted.

## Order (developer)

1. Deploy this backend.
2. `01_destination_schema.sql` (adds `place_type`, `admin_parent_id`, `slug` + indexes). Safe to run twice.
3. `02_destination_data.sql`. Safe to run twice. First run keeps a backup in
   `holidays_destination_geo_backup`, `holidays_tour_itinerary_geo_backup`,
   `holidays_destination_tag_rel_geo_backup`, `holidays_destination_geo_added`, `holidays_destination_geo_hide_list`.
4. `03_repoint_checks.sql` (read only). Re-point anything listed in query 1, re-run step 3.
5. Rebuild the website search text once: `POST /boxhilltravel_manager/tour/search/rebuild`
   (permission `boxhilltravel_manager:tour:edit`; returns the number of tours rebuilt).
6. Then publish plus-ui and the website (holidays).

Rollback: `02_destination_data_rollback.sql`, then (only with the old backend) `01_destination_schema_rollback.sql`.

## What step 3 changes

| | Rows |
|---|---|
| Level-3 rows renamed (`name_en` plain A-Z English, `name` native script NFC short form) | 2,759 of 5,308 (vs. the live tree) |
| Level-3 rows typed (`place_type`) | all 5,308 |
| Level-3 rows hidden | 1,110 (1,050 sub-level rows in mixed-level countries, 40 sub-divisions of the Hong Kong / Macau / Taiwan country rows, 5 level-3 copies of US territories that are also countries, 7 Indonesian + 2 Cape Verde island groups, 3 US Armed Forces, 2 old Greek units, stray Puerto Rico #5395) |
| Country rows hidden | 3 (Hong Kong S.A.R. #103, Macau S.A.R. #133, Taiwan #222) |
| Sub-level rows turned into City (Florence, Siena, Kandy, Marrakech, Paris, Cesky Krumlov...) | 47 |
| New City / Area rows with "In province" | 353 |
| Countries moved to another continent | 45 |

**Same-name rows (the 59 "duplicates" in the first report).** None is an exact copy: in the dataset each
is a different unit. 14 pairs are two real top-level places and both stay shown with clear English
names (Moscow City / Moscow Oblast, Altai Krai / Altai Republic, Almaty / Almaty Region, Tashkent /
Tashkent Region, Minsk / Minsk Region, Osh / Osh Region, Maputo / Maputo Province, Vientiane
Prefecture / Vientiane Province, Jelgava, Rezekne and Ventspils city / municipality, Lankaran, Shaki and
Yevlakh city / district). The others are a top-level unit with a lower-level unit of the same name
(district, prefecture, municipality, province, island group): the lower one is hidden by the
top-level rule. The row ids of a pair were assigned to the dataset entries in id order; the rows are
empty (no image, text, tours), so this only decides which id carries which name.

**Western Sahara.** The dataset's notes "(EH)" and "(EH-partial)" are removed from Morocco's English
and local names (e.g. "Laayoune-Sakia El Hamra").

**US territories.** Guam, American Samoa, Northern Mariana Islands, US Virgin Islands and US Minor
Outlying Islands exist both as countries and as level-3 rows under United States. The level-3 copies
are hidden; itinerary days and Popular/Featured entries that use them are re-pointed to the country
rows first (step 3b). Puerto Rico has no copy under United States (only the stray row #5395).

Row-by-row lists: `review/level3_changes.csv`, `review/new_places.csv`, `review/continent_moves.csv`.

A row is **never hidden while an itinerary day, country page content or a Popular/Featured entry
points at it**; `03_repoint_checks.sql` lists such rows. Hong Kong / Macau / Taiwan itinerary days are
re-pointed to the China rows (#1031, #1039, #1047) first (US territory copies likewise to their country rows); their Popular/Featured entries move to
China unless China already has the same tag; their page content (none published on the live site on
14 Dec 2026) stays on the hidden row and is no longer shown.

## Sources

- Live public API (read-only GET, 14 Dec 2026): `/api/v1/destination/tree` (5,563 rows),
  `available_tree`, `query_destination` (page content of the 41 tour countries + HK/Macau/Taiwan),
  `popular`, `featured`, `/tours/detail/code/{code}` for the 137 tours in the sitemap.
- countries-states-cities dataset (dr5hn, GitHub, `json/states.json`): the live rows came from it;
  5,274 of 5,308 rows match it. Used for type, level (to find mixed levels) and native names.
- Wikidata labels by each row's Wikidata ID (English + local language), used for native names.
- Vietnam: Resolution 202/2025/QH15 of the National Assembly (12 June 2025, in force 1 July 2025),
  Article 1, 23 mergers; checked item by item against the province links of the Vietnamese cities.
- Curated by hand: Vietnam's 34 names, China short names, English names for Indonesia, Chile,
  Mexico, Peru, Argentina, Czech and French regions, the 353 new places and 47 converted cities
  (`tools/places_curated.py`, `tools/gen.py`).

`tools/` regenerates the SQL: `match.py` (match rows to the dataset), `gen.py` (writes `02_*`),
`seed.py` / `snap.py` (local proof). Inputs are downloaded separately (see the scripts).

## Local proof (14 Dec 2026, local MySQL only)

Database `boxhilltravel_geo` seeded from the public tree (all 5,563 rows with their live IDs), the
137 live tours with itinerary days pointing at the destinations each tour lists, published page
content, Popular/Featured lists, plus one clearly-named test tour `ZZHKTEST` on the Hong Kong /
Macau country rows and the US "Guam" copy, a test Featured tag on Macau and one on the US "Virgin
Islands" copy. The 34 Vietnam rows were first edited "by hand"
(plain English names, Hue / Huế) to show the migration gives the same result either way.
This branch's backend ran on it (port 8089). Results:

- `02` run twice: identical summary both times (1,113 hidden, 353 added, 45 moved, 3 itinerary days re-pointed:
  two Hong Kong / Macau test days to China, one test day on the US "Guam" copy to the Guam country row; a test
  Featured tag on the US "Virgin Islands" copy moved to the country row).
- Rollback run twice: `CHECKSUM TABLE` of destinations, itinerary and tags identical to before the migration.
- Guard: an itinerary day pointed at Huelva (due to be hidden) kept Huelva shown, and `03` listed it.
- Tour cards now read `Hanoi, Lao Cai, Tuyen Quang` (VNHG) instead of `Hà Nội, Lào Cai, Tuyên Quang`.
- Admin search: `Hà Nội`, `ha noi` → Hanoi; `Huế` → Hue; `xian`, `西安` → Xi'an.
- Delete of Vietnam refused: "Cannot delete: "Vietnam" is still used by 70 itinerary day(s) in 9 tour(s) ...".
- "N tours" (`/api/v1/destination/tour_counts`) and the country filter (`/api/v1/tours/list` with
  `destinationId`) for every country, before → after:

| Country | N tours before | after | Country filter before | after |
|---|---|---|---|---|
| Argentina | 9 | 9 | 9 | 9 |
| Australia | 7 | 7 | 7 | 7 |
| Austria | 1 | 1 | 1 | 1 |
| Belgium | 1 | 1 | 1 | 1 |
| Bolivia | 3 | 3 | 3 | 3 |
| Botswana | 3 | 3 | 3 | 3 |
| Brazil | 4 | 4 | 4 | 4 |
| Bulgaria | 2 | 2 | 2 | 2 |
| Canada | 5 | 5 | 5 | 5 |
| Chile | 8 | 8 | 8 | 8 |
| China | 13 | 13 | 13 | 13 |
| Costa Rica | 6 | 6 | 6 | 6 |
| Croatia | 4 | 4 | 4 | 4 |
| Czech Republic | 1 | 1 | 1 | 1 |
| Egypt | 5 | 5 | 5 | 5 |
| France | 1 | 1 | 1 | 1 |
| Germany | 1 | 1 | 1 | 1 |
| Greece | 6 | 6 | 6 | 6 |
| Guam | 0 | 1 | 0 | 1 |
| Hong Kong S.A.R. | 1 | 0 | 1 | 0 |
| Hungary | 4 | 4 | 4 | 4 |
| Indonesia | 2 | 2 | 2 | 2 |
| Italy | 4 | 4 | 4 | 4 |
| Japan | 7 | 7 | 7 | 7 |
| Kenya | 5 | 5 | 5 | 5 |
| Macau S.A.R. | 1 | 0 | 1 | 0 |
| Mexico | 7 | 7 | 7 | 7 |
| Morocco | 5 | 5 | 5 | 5 |
| Namibia | 1 | 1 | 1 | 1 |
| Netherlands | 1 | 1 | 1 | 1 |
| New Zealand | 5 | 5 | 5 | 5 |
| Peru | 7 | 7 | 7 | 7 |
| Poland | 1 | 1 | 1 | 1 |
| Romania | 3 | 3 | 3 | 3 |
| Slovenia | 1 | 1 | 1 | 1 |
| South Africa | 6 | 6 | 6 | 6 |
| Sri Lanka | 5 | 5 | 5 | 5 |
| Tanzania | 6 | 6 | 6 | 6 |
| Thailand | 7 | 7 | 7 | 7 |
| Turkey | 5 | 5 | 5 | 5 |
| United States | 6 | 5 | 6 | 5 |
| Uruguay | 1 | 1 | 1 | 1 |
| Vietnam | 11 | 11 | 11 | 11 |
| Zimbabwe | 3 | 3 | 3 | 3 |

(Hong Kong S.A.R. 1 → 0, Macau S.A.R. 1 → 0, United States 6 → 5 and Guam 0 → 1 are only the local test tour
`ZZHKTEST`, which now counts under China and Guam. The 41 real tour countries are unchanged.)
