// Literal palette algorithm from Gift/src/music-theme.ts. This small sampling canvas
// only derives artwork colors; the moon surface remains the WebGPU shader.
(() => {
  const FALLBACK_ACCENT = "132 148 201";

  function hslToRgb(hue, saturation, lightness) {
    const chroma = (1 - Math.abs(2 * lightness - 1)) * saturation;
    const segment = hue / 60;
    const secondary = chroma * (1 - Math.abs(segment % 2 - 1));
    const [red, green, blue] = segment < 1
      ? [chroma, secondary, 0]
      : segment < 2
      ? [secondary, chroma, 0]
      : segment < 3
      ? [0, chroma, secondary]
      : segment < 4
      ? [0, secondary, chroma]
      : segment < 5
      ? [secondary, 0, chroma]
      : [chroma, 0, secondary];
    const offset = lightness - chroma / 2;
    return [red, green, blue].map((channel) => Math.round((channel + offset) * 255));
  }

  function temperArtworkColor({ r, g, b }) {
    const red = Math.min(255, Math.max(0, r)) / 255;
    const green = Math.min(255, Math.max(0, g)) / 255;
    const blue = Math.min(255, Math.max(0, b)) / 255;
    const maximum = Math.max(red, green, blue);
    const minimum = Math.min(red, green, blue);
    const delta = maximum - minimum;
    const lightness = (maximum + minimum) / 2;
    const saturation = delta === 0 ? 0 : delta / (1 - Math.abs(2 * lightness - 1));
    const hue = delta === 0
      ? 225
      : maximum === red
      ? 60 * (((green - blue) / delta) % 6)
      : maximum === green
      ? 60 * ((blue - red) / delta + 2)
      : 60 * ((red - green) / delta + 4);
    return hslToRgb(
      hue < 0 ? hue + 360 : hue,
      Math.min(.52, Math.max(.24, saturation)),
      Math.min(.68, Math.max(.62, lightness)),
    );
  }

  function resolve(sample) {
    if (!sample) {
      return {
        accent: `rgb(${FALLBACK_ACCENT})`,
        accentRgb: FALLBACK_ACCENT,
        source: "fallback",
      };
    }
    const accentRgb = temperArtworkColor(sample).join(" ");
    return { accent: `rgb(${accentRgb})`, accentRgb, source: "artwork" };
  }

  function fromPixels(pixels) {
    const buckets = new Map();
    for (let index = 0; index < pixels.length; index += 4) {
      const r = pixels[index], g = pixels[index + 1], b = pixels[index + 2];
      if (pixels[index + 3] < 160) continue;
      const maximum = Math.max(r, g, b), minimum = Math.min(r, g, b);
      const lightness = (maximum + minimum) / 510, chroma = (maximum - minimum) / 255;
      if (lightness < .08 || lightness > .92 || chroma < .06) continue;
      const weight = .25 + chroma * 1.4 + (1 - Math.abs(lightness - .56)) * .35;
      const key = `${r >> 5}-${g >> 5}-${b >> 5}`;
      const bucket = buckets.get(key) ?? { r: 0, g: 0, b: 0, weight: 0 };
      bucket.r += r * weight;
      bucket.g += g * weight;
      bucket.b += b * weight;
      bucket.weight += weight;
      buckets.set(key, bucket);
    }
    const dominant = [...buckets.values()].sort((a, b) => b.weight - a.weight)[0];
    if (!dominant) return resolve(null);
    return resolve({
      r: dominant.r / dominant.weight,
      g: dominant.g / dominant.weight,
      b: dominant.b / dominant.weight,
    });
  }

  async function extract(artworkUrl) {
    if (!artworkUrl || typeof document === "undefined") return resolve(null);
    try {
      const image = new Image();
      image.decoding = "async";
      image.crossOrigin = "anonymous";
      image.src = artworkUrl;
      await image.decode();
      const canvas = document.createElement("canvas");
      canvas.width = 36;
      canvas.height = 36;
      const context = canvas.getContext("2d", { willReadFrequently: true });
      if (!context) return resolve(null);
      context.drawImage(image, 0, 0, 36, 36);
      return fromPixels(context.getImageData(0, 0, 36, 36).data);
    } catch {
      return resolve(null);
    }
  }

  globalThis.GiftTheme = Object.freeze({ extract, resolve, fromPixels });
})();
