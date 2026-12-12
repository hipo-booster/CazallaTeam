const { existsSync } = require('node:fs');
const { resolve } = require('node:path');
const { env, loadEnvFile } = require('node:process');

const localEnv = resolve(__dirname, '../.env');
if (existsSync(localEnv)) loadEnvFile(localEnv);
loadEnvFile(resolve(__dirname, '../.env.example'));

function httpUrl(name) {
  const url = new URL(env[name]);
  if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password || url.hash) {
    throw new Error(`${name} debe ser una URL HTTP(S) sin credenciales ni fragmento`);
  }
  return url;
}

const recommendations = httpUrl('RECOMMENDATIONS_URL');
const commerce = httpUrl('COMMERCE_URL');
if (commerce.pathname !== '/' || commerce.search) {
  throw new Error('COMMERCE_URL debe indicar el origen del servicio de comercio, sin ruta ni consulta');
}

module.exports = {
  '^/api/recommendations(?:\\?.*)?$': {
    target: recommendations.origin,
    changeOrigin: true,
    rewrite: () => recommendations.pathname + recommendations.search,
  },
  '^/api/': {
    target: commerce.origin,
    changeOrigin: true,
  },
};
