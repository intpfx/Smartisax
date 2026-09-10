// Optional real GPU gate: deno run --unstable-webgpu src/test/js/verify-gift-webgpu.mjs
// This is a macOS/local Deno WebGPU readback, not Android WebView acceptance.
import '../../main/assets/music/gift-renderer.js';

const adapter = await navigator.gpu?.requestAdapter();
if (!adapter) throw new Error('No WebGPU adapter is available; GPU validation did not run.');
const device = await adapter.requestDevice();
const shader = device.createShaderModule({ code: globalThis.GIFT_DREAM_SHADER });
const compilation = await shader.getCompilationInfo();
const errors = compilation.messages.filter((message) => message.type === 'error');
if (errors.length) throw new Error(JSON.stringify(errors));
const pipeline = await device.createRenderPipelineAsync({
  layout: 'auto', vertex: { module: shader, entryPoint: 'vertexMain' },
  fragment: { module: shader, entryPoint: 'fragmentFull', constants: { EXPERIMENT_VARIANT: 0 },
    targets: [{ format: 'rgba8unorm' }] },
  primitive: { topology: 'triangle-list', cullMode: 'none' },
});

async function readFrame(width, height, uniforms) {
  const texture = device.createTexture({ size: [width, height], format: 'rgba8unorm',
    usage: GPUTextureUsage.RENDER_ATTACHMENT | GPUTextureUsage.COPY_SRC });
  const uniform = device.createBuffer({ size: 144, usage: GPUBufferUsage.UNIFORM | GPUBufferUsage.COPY_DST });
  device.queue.writeBuffer(uniform, 0, uniforms);
  const group = device.createBindGroup({ layout: pipeline.getBindGroupLayout(0),
    entries: [{ binding: 0, resource: { buffer: uniform } }] });
  const bytesPerRow = Math.ceil(width * 4 / 256) * 256;
  const buffer = device.createBuffer({ size: bytesPerRow * height,
    usage: GPUBufferUsage.COPY_DST | GPUBufferUsage.MAP_READ });
  try {
    const encoder = device.createCommandEncoder();
    const pass = encoder.beginRenderPass({ colorAttachments: [{ view: texture.createView(),
      clearValue: [0, 0, 0, 0], loadOp: 'clear', storeOp: 'store' }] });
    pass.setPipeline(pipeline); pass.setBindGroup(0, group); pass.draw(3); pass.end();
    encoder.copyTextureToBuffer({ texture }, { buffer, bytesPerRow }, [width, height]);
    device.queue.submit([encoder.finish()]);
    await buffer.mapAsync(GPUMapMode.READ);
    const raw = new Uint8Array(buffer.getMappedRange()), pixels = new Uint8Array(width * height * 4);
    for (let y = 0; y < height; y++) pixels.set(raw.subarray(y * bytesPerRow, y * bytesPerRow + width * 4), y * width * 4);
    buffer.unmap();
    return pixels;
  } finally { buffer.destroy(); texture.destroy(); uniform.destroy(); }
}

const frames = [];
try {
  for (const [width, height] of [[390, 844], [844, 390]]) {
    for (const scale of [1, .84]) {
      // Gift's settled MusicExperience host: E4 compiles E0 and uniform[25]
      // activates the exact sphere-mask skip. Other sensors remain neutral.
      const source = new Float32Array(36);
      source.set([width, height, 9.25, 9.25]);
      source.set([1, 1, 1, 1], 20); source.set([scale, 1, 23, 0], 24);
      const migrated = GiftRenderer.packUniforms(new Float32Array(36), {
        width, height, cssWidth: width, cssHeight: height, clock: 9.25, scale,
        moon: GiftRenderer.geometry(width, height),
      });
      const expected = await readFrame(width, height, source), actual = await readFrame(width, height, migrated);
      let maxChannelError = 0, totalError = 0, changedChannels = 0, opaquePixels = 0;
      for (let index = 0; index < actual.length; index++) {
        const error = Math.abs(actual[index] - expected[index]);
        maxChannelError = Math.max(maxChannelError, error); totalError += error;
        if (error) changedChannels++;
        if (index % 4 === 3 && actual[index] === 255) opaquePixels++;
      }
      if (maxChannelError > 1 || opaquePixels === 0) throw new Error('Gift GPU frame parity failed.');
      frames.push({ width, height, scale, maxChannelError, meanChannelError: totalError / actual.length,
        changedChannels, opaquePixels });
    }
  }
} finally { device.destroy(); }
console.log(JSON.stringify({ runtime: 'Local Deno native WebGPU; not Android WebView', compilationErrors: 0, frames }, null, 2));
