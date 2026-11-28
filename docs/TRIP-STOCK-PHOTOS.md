# Bundled travel photographs

The Trips register contains exactly ten generic travel stock photos, stored as
`core/design/src/commonMain/composeResources/drawable/trip_stock_00.jpg` through
`trip_stock_09.jpg`. Total size: 593,230 bytes. These are not AI-generated images,
receipt photos, or representations of any particular trip's destination.

Source: Pexels. License checked 2026-11-28: https://www.pexels.com/license/ .
The license allows free use and modification in apps; it prohibits standalone stock
redistribution, implied endorsement, and use as a trademark, among other restrictions.
The photos are used as decorative card backgrounds within Ariadne, not a stock gallery.
Downloaded image-search renditions were converted to optimized JPEG, without upscaling;
EXIF is not retained. Rendering crops to the thumbnail's rounded rectangle.

| File suffix | Subject | Photographer | Source |
| --- | --- | --- | --- |
| 00 | Aircraft wing over clouds | Guilherme Rossi | https://www.pexels.com/photo/1815396/ |
| 01 | Packed suitcase | Kindel Media | https://www.pexels.com/photo/8212224/ |
| 02 | Travel accessories | Taryn Elliott | https://www.pexels.com/photo/5405598/ |
| 03 | Airplane wing | wendel moretti | https://www.pexels.com/photo/1816602/ |
| 04 | Airport waiting hall | Furi | https://www.pexels.com/photo/9356711/ |
| 05 | Compass and camera | cottonbro studio | https://www.pexels.com/photo/5370912/ |
| 06 | Window view | Pavel Podshivalov | https://www.pexels.com/photo/9678848/ |
| 07 | Camera and map | Taryn Elliott | https://www.pexels.com/photo/5405597/ |
| 08 | Clouds from an airplane | Soudha J. | https://www.pexels.com/photo/16381917/ |
| 09 | Airplane in blue sky | Mr Cool Hitman | https://www.pexels.com/photo/39039251/ |

The bundled `composeResources/files/trip-stock-credits.json` includes the same provenance
and SHA-256 checksums. `ArtifactAdversarialTest` decodes all ten files and checks their
uniqueness, dimensions, total byte budget, checksums and resource references.

Assignment is a cycle: sort the complete register by start date then ID, and take
`index % 10`. Trip 11 repeats photo 1, trip 21 repeats it again. Filters and active-trip
highlighting happen **after** assignment, so those actions never reshuffle the images.
No image URL is contacted at runtime, and no photo database/schema migration is needed.
Deleting a trip or inserting a backdated trip can shift later cover slots; this is a
rotating decorative stock set, not user-selected/persisted cover art.
