const MAX_FILE_BYTES = 2 * 1024 * 1024;
const MAX_ROWS = 100;

function parseCsv(text) {
  const rows = [];
  let row = [];
  let field = '';
  let quoted = false;

  for (let index = 0; index < text.length; index += 1) {
    const character = text[index];
    if (quoted) {
      if (character === '"' && text[index + 1] === '"') {
        field += '"';
        index += 1;
      } else if (character === '"') {
        quoted = false;
      } else {
        field += character;
      }
    } else if (character === '"' && field.length === 0) {
      quoted = true;
    } else if (character === ',') {
      row.push(field);
      field = '';
    } else if (character === '\n' || character === '\r') {
      if (character === '\r' && text[index + 1] === '\n') index += 1;
      row.push(field);
      if (row.some((cell) => cell.length > 0)) rows.push(row);
      row = [];
      field = '';
    } else {
      field += character;
    }
  }

  if (quoted) throw new Error('The model CSV contains an unclosed quoted field.');
  row.push(field);
  if (row.some((cell) => cell.length > 0)) rows.push(row);
  return rows;
}

function finiteFeatureRecord(values, rowNumber) {
  if (!values || typeof values !== 'object' || Array.isArray(values)) {
    throw new Error(`Model row ${rowNumber} must contain a features object.`);
  }
  const features = {};
  for (const [name, value] of Object.entries(values)) {
    if (typeof value !== 'number' || !Number.isFinite(value)) {
      throw new Error(`Model feature ${name} in row ${rowNumber} must be a finite number.`);
    }
    features[name] = value;
  }
  return features;
}

export async function parseSensorFeatureFile(file) {
  if (!file || file.size === 0) throw new Error('Choose a non-empty model feature file.');
  if (file.size > MAX_FILE_BYTES) throw new Error('Model data files must not exceed 2 MB.');

  const extension = file.name?.split('.').pop()?.toLowerCase();
  const text = (await file.text()).replace(/^\uFEFF/, '');
  let records;

  if (extension === 'csv') {
    const rows = parseCsv(text);
    if (rows.length < 2) throw new Error('CSV must contain model feature headers and at least one row.');
    const headers = rows[0].map((header) => header.trim());
    if (headers.some((header) => !header) || new Set(headers).size !== headers.length) {
      throw new Error('CSV model feature names must be non-empty and unique.');
    }
    records = rows.slice(1).map((cells, index) => {
      if (cells.length !== headers.length) {
        throw new Error(`CSV row ${index + 2} does not match the model feature header.`);
      }
      const values = {};
      headers.forEach((header, column) => {
        const value = Number(cells[column].trim());
        if (!cells[column].trim() || !Number.isFinite(value)) {
          throw new Error(`Invalid finite number for ${header} in row ${index + 2}.`);
        }
        values[header] = value;
      });
      return values;
    });
  } else if (extension === 'json') {
    let payload;
    try {
      payload = JSON.parse(text);
    } catch {
      throw new Error('The uploaded JSON file could not be parsed.');
    }
    records = Array.isArray(payload) ? payload : payload?.records;
    if (!Array.isArray(records)) {
      throw new Error('JSON must be an array of feature rows or an object with a records array.');
    }
    records = records.map((record, index) => (
      finiteFeatureRecord(record?.features ?? record, index + 1)
    ));
  } else {
    throw new Error('Only CSV and JSON model feature files are supported.');
  }

  if (!records.length) throw new Error('The file contains no model input rows.');
  if (records.length > MAX_ROWS) throw new Error('A maximum of 100 model rows can be predicted at once.');
  return records;
}

function predictRow(model, features, rowNumber) {
  const missing = model.featureNames.filter((name) => !(name in features));
  if (missing.length) {
    throw new Error(`Missing model feature(s) in row ${rowNumber}: ${missing.join(', ')}.`);
  }
  const values = model.featureNames.map((name) => features[name]);
  if (values.some((value) => typeof value !== 'number' || !Number.isFinite(value))) {
    throw new Error(`Model row ${rowNumber} must contain finite numeric features.`);
  }

  const totals = model.classes.map(() => 0);
  for (const tree of model.trees) {
    let node = 0;
    while (tree.left[node] !== -1) {
      const featureIndex = tree.feature[node];
      node = values[featureIndex] <= tree.threshold[node]
        ? tree.left[node]
        : tree.right[node];
    }
    const leafValues = tree.values[node];
    const leafTotal = leafValues.reduce((sum, value) => sum + value, 0);
    if (!(leafTotal > 0)) throw new Error('The sensor model contains an invalid leaf.');
    leafValues.forEach((value, index) => {
      totals[index] += value / leafTotal;
    });
  }

  const probabilities = totals.map((total) => total / model.trees.length);
  let bestClass = 0;
  for (let index = 1; index < probabilities.length; index += 1) {
    if (probabilities[index] > probabilities[bestClass]) bestClass = index;
  }
  return {
    row: rowNumber,
    prediction: model.classes[bestClass],
    targetName: model.targetName,
    probabilities: Object.fromEntries(
      model.classes.map((label, index) => [String(label), probabilities[index]]),
    ),
    features,
  };
}

export function predictSensorRows(model, records) {
  if (!Array.isArray(model?.featureNames) || !Array.isArray(model?.classes)
      || !Array.isArray(model?.trees) || model.trees.length === 0) {
    throw new Error('The browser sensor model artifact is invalid.');
  }
  return {
    predictions: records.map((record, index) => predictRow(model, record, index + 1)),
  };
}
