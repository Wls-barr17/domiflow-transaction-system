// Colour families shared by tailwind.config.js and scripts/generate-themes.mjs.
// Neutral aliases follow the theme's neutral scale; brand aliases follow its brand colour.
export const STATUS_FAMILIES = ['red', 'green', 'emerald', 'amber', 'yellow', 'lime', 'blue', 'sky', 'indigo', 'violet', 'purple', 'rose', 'pink', 'cyan', 'teal'];
export const NEUTRAL_ALIASES = ['slate', 'gray', 'zinc', 'neutral', 'stone'];
export const BRAND_ALIASES = ['brand', 'orange'];
export const FAMILIES = [...NEUTRAL_ALIASES, ...BRAND_ALIASES, ...STATUS_FAMILIES];
