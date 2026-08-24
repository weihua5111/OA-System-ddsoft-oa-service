{
  "extends": [
    "@vue/eslint-config-typescript",
    "@vue/eslint-config-prettier",
    "plugin:prettier/recommended"
  ],
  "env": {
    "browser": true,
    "es2022": true,
    "node": true
  },
  "parserOptions": {
    "ecmaVersion": 2022,
    "sourceType": "module"
  },
  "rules": {
    // ========== TypeScript 严格模式 ==========
    "@typescript-eslint/no-explicit-any": "error",
    "@typescript-eslint/no-unused-vars": ["error", { "argsIgnorePattern": "^_" }],
    "@typescript-eslint/explicit-module-boundary-types": "off",
    "@typescript-eslint/no-inferrable-types": "off",
    "@typescript-eslint/consistent-type-imports": ["error", { "prefer": "type-imports" }],

    // ========== Vue 3 规范 ==========
    "vue/multi-word-component-names": "off",  // 允许单字组件名（根据项目习惯）
    "vue/no-v-html": "warn",  // v-html需要谨慎使用
    "vue/component-tags-order": ["error", {
      "order": ["template", "script", "style"]
    }],

    // ========== 通用规范 ==========
    "no-console": ["warn", { "allow": ["warn", "error"] }],
    "no-debugger": "error",
    "prefer-const": "error",
    "no-var": "error",
    "object-shorthand": ["error", "always"],

    // ========== 性能相关 ==========
    "react-hooks/exhaustive-deps": "off",  // Vue不使用这个

    // ========== 代码风格 ==========
    "arrow-parens": ["error", "as-needed"],
    "comma-dangle": ["error", "always-multiline"],
    "semi": ["error", "never"],
    "quotes": ["error", "single", { "avoidEscape": true }],
    "indent": ["error", 2, { "SwitchCase": 1 }],

    // ========== 导入规范 ==========
    "import/order": ["error", {
      "groups": ["builtin", "external", "internal", "parent", "sibling", "index"],
      "alphabetize": { "order": "asc", "caseInsensitive": true },
      "newlines-between": "always"
    }],

    // ========== 复杂度限制 ==========
    "complexity": ["warn", 10],
    "max-lines": ["warn", 300],
    "max-lines-per-function": ["warn", 50],
    "max-depth": ["warn", 4]
  },
  "overrides": [
    {
      "files": ["*.vue"],
      "rules": {
        "vue/script-setup-uses-vars": "error"
      }
    },
    {
      "files": ["*.test.ts", "*.spec.ts", "**/tests/**"],
      "env": { "mocha": true, "jest": true, "vitest": true },
      "rules": {
        "no-console": "off"
      }
    },
    {
      "files": ["vite.config.ts", "*.config.ts"],
      "rules": {
        "import/no-extraneous-dependencies": "off"
      }
    }
  ]
}
