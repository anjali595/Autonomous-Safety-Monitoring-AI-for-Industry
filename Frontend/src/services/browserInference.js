import { predictSensorRows, parseSensorFeatureFile } from './browserSensorModel';

const SENSOR_MODEL_URL = `${import.meta.env.BASE_URL}models/sensor-model.json`;
const PPE_MODEL_URL = `${import.meta.env.BASE_URL}models/ppe-model.onnx`;
const PPE_METADATA_URL = `${import.meta.env.BASE_URL}models/ppe-model.json`;
const MAX_IMAGE_PIXELS = 24_000_000;
const MAX_IMAGE_BYTES = 10 * 1024 * 1024;
const MAX_VIDEO_BYTES = 100 * 1024 * 1024;
const MAX_VIDEO_SECONDS = 60;
const VIDEO_SAMPLE_SECONDS = 2;
const MAX_VIDEO_FRAMES = 30;
const CONFIDENCE_THRESHOLD = 0.25;
const NMS_THRESHOLD = 0.7;

let sensorModelPromise;
let visionSessionPromise;

async function fetchJson(url) {
  const response = await fetch(url);
  if (!response.ok) throw new Error(`Could not load browser model asset (${response.status}).`);
  return response.json();
}

async function assetExists(url) {
  const response = await fetch(url, { method: 'HEAD' });
  return response.ok;
}

export async function getBrowserInferenceStatus() {
  const browserSupportsWasm = typeof WebAssembly !== 'undefined';
  if (!browserSupportsWasm) return { sensorEnabled: false, visionEnabled: false };
  const [sensorEnabled, visionEnabled] = await Promise.all([
    assetExists(SENSOR_MODEL_URL),
    assetExists(PPE_MODEL_URL),
  ]);
  return { sensorEnabled, visionEnabled };
}

async function loadSensorModel() {
  sensorModelPromise ||= fetchJson(SENSOR_MODEL_URL);
  try {
    return await sensorModelPromise;
  } catch (error) {
    sensorModelPromise = undefined;
    throw error;
  }
}

export async function predictSensorFeatureFile(file) {
  const [model, records] = await Promise.all([
    loadSensorModel(),
    parseSensorFeatureFile(file),
  ]);
  return predictSensorRows(model, records);
}

async function loadVisionRuntime() {
  const runtime = await import('onnxruntime-web/wasm');
  runtime.env.wasm.numThreads = 1;
  runtime.env.wasm.proxy = false;
  return runtime;
}

async function loadVisionSession() {
  visionSessionPromise ||= (async () => {
    const [runtime, metadata] = await Promise.all([
      loadVisionRuntime(),
      fetchJson(PPE_METADATA_URL),
    ]);
    const session = await runtime.InferenceSession.create(PPE_MODEL_URL, {
      executionProviders: ['wasm'],
      graphOptimizationLevel: 'all',
    });
    return { runtime, session, metadata };
  })();
  try {
    return await visionSessionPromise;
  } catch (error) {
    visionSessionPromise = undefined;
    throw error;
  }
}

function createCanvas() {
  const canvas = document.createElement('canvas');
  return canvas;
}

function prepareInput(image, width, height, inputSize) {
  if (!width || !height || width * height > MAX_IMAGE_PIXELS) {
    throw new Error('Image dimensions must be valid and no larger than 24 megapixels.');
  }
  const scale = Math.min(inputSize / width, inputSize / height);
  const resizedWidth = Math.round(width * scale);
  const resizedHeight = Math.round(height * scale);
  const padX = Math.floor((inputSize - resizedWidth) / 2);
  const padY = Math.floor((inputSize - resizedHeight) / 2);
  const canvas = createCanvas();
  canvas.width = inputSize;
  canvas.height = inputSize;
  const context = canvas.getContext('2d', { willReadFrequently: true });
  if (!context) throw new Error('This browser cannot prepare image input for inference.');
  context.fillStyle = 'rgb(114,114,114)';
  context.fillRect(0, 0, inputSize, inputSize);
  context.drawImage(image, padX, padY, resizedWidth, resizedHeight);

  const rgba = context.getImageData(0, 0, inputSize, inputSize).data;
  const planeSize = inputSize * inputSize;
  const input = new Float32Array(planeSize * 3);
  for (let pixel = 0; pixel < planeSize; pixel += 1) {
    input[pixel] = rgba[pixel * 4] / 255;
    input[planeSize + pixel] = rgba[pixel * 4 + 1] / 255;
    input[planeSize * 2 + pixel] = rgba[pixel * 4 + 2] / 255;
  }
  return { input, scale, padX, padY };
}

function tensorValue(tensor, channelsFirst, anchor, channel, anchorCount, channelCount) {
  const index = channelsFirst
    ? channel * anchorCount + anchor
    : anchor * channelCount + channel;
  return tensor.data[index];
}

function intersectionOverUnion(left, right) {
  const x1 = Math.max(left[0], right[0]);
  const y1 = Math.max(left[1], right[1]);
  const x2 = Math.min(left[2], right[2]);
  const y2 = Math.min(left[3], right[3]);
  const intersection = Math.max(0, x2 - x1) * Math.max(0, y2 - y1);
  const leftArea = Math.max(0, left[2] - left[0]) * Math.max(0, left[3] - left[1]);
  const rightArea = Math.max(0, right[2] - right[0]) * Math.max(0, right[3] - right[1]);
  return intersection / Math.max(leftArea + rightArea - intersection, Number.EPSILON);
}

function decodeDetections(tensor, names, transform, timestampSeconds, maximumDetections) {
  const [batchSize, secondDimension, thirdDimension] = tensor.dims;
  const channelCount = names.length + 4;
  const channelsFirst = secondDimension === channelCount;
  const anchorCount = channelsFirst ? thirdDimension : secondDimension;
  if (batchSize !== 1 || (!channelsFirst && thirdDimension !== channelCount)) {
    throw new Error('The YOLO model output format is not supported by this browser inference adapter.');
  }

  const candidates = [];
  for (let anchor = 0; anchor < anchorCount; anchor += 1) {
    let bestClass = 0;
    let confidence = 0;
    for (let classIndex = 0; classIndex < names.length; classIndex += 1) {
      const score = tensorValue(tensor, channelsFirst, anchor, classIndex + 4, anchorCount, channelCount);
      if (score > confidence) {
        confidence = score;
        bestClass = classIndex;
      }
    }
    if (confidence < CONFIDENCE_THRESHOLD) continue;

    const centerX = tensorValue(tensor, channelsFirst, anchor, 0, anchorCount, channelCount);
    const centerY = tensorValue(tensor, channelsFirst, anchor, 1, anchorCount, channelCount);
    const width = tensorValue(tensor, channelsFirst, anchor, 2, anchorCount, channelCount);
    const height = tensorValue(tensor, channelsFirst, anchor, 3, anchorCount, channelCount);
    const [imageWidth, imageHeight] = transform.imageSize;
    const left = Math.max(0, (centerX - width / 2 - transform.padX) / transform.scale);
    const top = Math.max(0, (centerY - height / 2 - transform.padY) / transform.scale);
    const right = Math.min(imageWidth, (centerX + width / 2 - transform.padX) / transform.scale);
    const bottom = Math.min(imageHeight, (centerY + height / 2 - transform.padY) / transform.scale);
    if (right <= left || bottom <= top) continue;
    candidates.push({
      classId: bestClass,
      className: names[bestClass],
      confidence,
      boundingBox: [left, top, right, bottom],
      timestampSeconds,
    });
  }

  const selected = [];
  for (let classId = 0; classId < names.length; classId += 1) {
    const classCandidates = candidates
      .filter((candidate) => candidate.classId === classId)
      .sort((left, right) => right.confidence - left.confidence)
      .slice(0, Math.max(maximumDetections, 300));
    while (classCandidates.length) {
      const best = classCandidates.shift();
      selected.push(best);
      for (let index = classCandidates.length - 1; index >= 0; index -= 1) {
        if (intersectionOverUnion(best.boundingBox, classCandidates[index].boundingBox) > NMS_THRESHOLD) {
          classCandidates.splice(index, 1);
        }
      }
    }
  }
  return selected.sort((left, right) => right.confidence - left.confidence).slice(0, maximumDetections);
}

async function inferFrame(image, width, height, timestampSeconds, maxDetections) {
  const { runtime, session, metadata } = await loadVisionSession();
  const inputSize = metadata.inputSize;
  const transform = prepareInput(image, width, height, inputSize);
  transform.imageSize = [width, height];
  const tensor = new runtime.Tensor('float32', transform.input, [1, 3, inputSize, inputSize]);
  const outputs = await session.run({ [session.inputNames[0]]: tensor });
  const output = outputs[session.outputNames[0]];
  return decodeDetections(output, metadata.names, transform, timestampSeconds, maxDetections);
}

async function predictImage(file) {
  let bitmap;
  try {
    bitmap = await createImageBitmap(file);
  } catch {
    throw new Error('This browser could not decode the selected image.');
  }
  try {
    const detections = await inferFrame(bitmap, bitmap.width, bitmap.height, 0, 300);
    return {
      mediaType: 'image',
      durationSeconds: 0,
      sampledFrames: 1,
      detections,
      detectionCount: detections.length,
    };
  } finally {
    bitmap.close();
  }
}

function waitForVideoEvent(video, eventName, timeoutMs = 15_000) {
  return new Promise((resolve, reject) => {
    const timeout = window.setTimeout(() => {
      cleanup();
      reject(new Error('The browser could not decode the selected video.'));
    }, timeoutMs);
    const cleanup = () => {
      window.clearTimeout(timeout);
      video.removeEventListener(eventName, onSuccess);
      video.removeEventListener('error', onError);
    };
    const onSuccess = () => {
      cleanup();
      resolve();
    };
    const onError = () => {
      cleanup();
      reject(new Error('The browser could not decode the selected video.'));
    };
    video.addEventListener(eventName, onSuccess, { once: true });
    video.addEventListener('error', onError, { once: true });
  });
}

async function seekVideo(video, timestamp) {
  if (Math.abs(video.currentTime - timestamp) < 0.001) return;
  const seeked = waitForVideoEvent(video, 'seeked');
  video.currentTime = timestamp;
  await seeked;
}

async function predictVideo(file) {
  const url = URL.createObjectURL(file);
  const video = document.createElement('video');
  video.preload = 'metadata';
  video.muted = true;
  video.playsInline = true;
  video.src = url;
  try {
    const metadataLoaded = waitForVideoEvent(video, 'loadedmetadata');
    video.load();
    await metadataLoaded;
    if (video.readyState < HTMLMediaElement.HAVE_CURRENT_DATA) {
      await waitForVideoEvent(video, 'loadeddata');
    }
    if (!Number.isFinite(video.duration) || video.duration <= 0) {
      throw new Error('The selected video does not contain readable frames.');
    }
    if (video.duration > MAX_VIDEO_SECONDS) throw new Error('Videos must be 60 seconds or shorter.');
    if (video.videoWidth * video.videoHeight > MAX_IMAGE_PIXELS) {
      throw new Error('Video frames must not exceed 24 megapixels.');
    }

    const sampledFrames = Math.min(
      MAX_VIDEO_FRAMES,
      Math.max(1, Math.ceil(video.duration / VIDEO_SAMPLE_SECONDS)),
    );
    const detections = [];
    const maxDetectionsPerFrame = Math.max(1, Math.floor(1000 / sampledFrames));
    for (let index = 0; index < sampledFrames; index += 1) {
      const timestamp = Math.min(index * VIDEO_SAMPLE_SECONDS, Math.max(video.duration - 1 / 30, 0));
      await seekVideo(video, timestamp);
      const frameDetections = await inferFrame(
        video, video.videoWidth, video.videoHeight, timestamp, maxDetectionsPerFrame,
      );
      detections.push(...frameDetections);
    }
    return {
      mediaType: 'video',
      durationSeconds: Number(video.duration.toFixed(3)),
      sampledFrames,
      detections,
      detectionCount: detections.length,
    };
  } finally {
    video.removeAttribute('src');
    video.load();
    URL.revokeObjectURL(url);
  }
}

export async function predictVisionFile(file) {
  if (!file || file.size === 0) throw new Error('Choose a non-empty image or video file.');
  const isVideo = file.type.startsWith('video/')
    || /\.(mp4|mov|avi|mkv|webm)$/i.test(file.name);
  if (isVideo) {
    if (file.size > MAX_VIDEO_BYTES) throw new Error('Videos must not exceed 100 MB.');
    return predictVideo(file);
  }
  if (file.size > MAX_IMAGE_BYTES) throw new Error('Images must not exceed 10 MB.');
  return predictImage(file);
}
