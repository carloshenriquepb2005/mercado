/**
 * Polyfills para WebViews Android antigos (ex.: Samsung J7 com Android 10 e
 * Android System WebView desatualizado). O Angular usa Object.hasOwn (Chrome 93+).
 */
if (typeof Object.hasOwn !== 'function') {
  Object.defineProperty(Object, 'hasOwn', {
    value: (target: object, key: PropertyKey): boolean =>
      Object.prototype.hasOwnProperty.call(target, key),
    configurable: true,
    writable: true
  });
}
