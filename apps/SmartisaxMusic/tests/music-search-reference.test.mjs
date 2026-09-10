// Optional source comparison: run against an actual read-only Gift checkout.
// GIFT_REFERENCE_ROOT overrides the sibling checkout; CI without Gift reports a skip.
import test from "node:test";
import assert from "node:assert/strict";
import { existsSync } from "node:fs";
import { fileURLToPath, pathToFileURL } from "node:url";
import { resolve } from "node:path";
import "../src/main/assets/music/music-search-orbit.js";

const root = process.env.GIFT_REFERENCE_ROOT ||
  fileURLToPath(new URL("../../../../Gift/", import.meta.url));
const reference = resolve(root, "src/music-search-orbit.ts");
test(
  "search layout, selected song and release match the live Gift source across 16445 samples",
  { skip: !existsSync(reference) },
  async (t) => {
    const gift = await import(pathToFileURL(reference).href);
    const android = globalThis.SmartisaxSearchOrbit;
    let samples = 0;
    // Orbit angles are viewport-independent; portrait/wide radius and typography
    // come from the copied Gift CSS and must additionally be checked in a browser.
    for (let count = 0; count <= 64; count++) {
      for (let rotation = -450; rotation <= 180; rotation += 2.5) {
        const label = `count=${count}, rotation=${rotation}`;
        assert.deepEqual(
          android.resolveMusicSearchOrbitLayout(count, rotation),
          gift.resolveMusicSearchOrbitLayout(count, rotation),
          label,
        );
        assert.equal(
          android.resolveMusicSearchOrbitSelectedIndex(count, rotation),
          gift.resolveMusicSearchOrbitSelectedIndex(count, rotation),
          label,
        );
        assert.equal(
          android.resolveMusicSearchOrbitReleaseRotation(
            rotation,
            .001 * rotation,
            count,
          ),
          gift.resolveMusicSearchOrbitReleaseRotation(
            rotation,
            .001 * rotation,
            count,
          ),
          label,
        );
        samples++;
      }
    }
    t.diagnostic(
      `Gift source parity PASS: ${samples} layout, selection and release cases; reference=${reference}`,
    );
  },
);
