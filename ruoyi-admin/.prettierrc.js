{
  "semi": false,
  "singleQuote": true,
  "quoteProps": "as-needed",
  "trailingComma": "es5",
  "bracketSpacing": true,
  "bracketSameLine": false,
  "arrowParens": "always",
  "printWidth": 100,
  "tabWidth": 2,
  "useTabs": false,
  "endOfLine": "lf",
  "embeddedLanguageFormatting": "auto",

  // Vue 文件格式化
  "vueIndentScriptAndStyle": false,

  // 针对不同文件的配置
  "overrides": [
    {
      "files": ["*.vue"],
      "options": {
        "tabWidth": 2,
        "useTabs": false
      }
    },
    {
      "files": ["*.md", "*.json", "*.yaml", "*.yml"],
      "options": {
        "tabWidth": 2,
        "useTabs": false
      }
    },
    {
      "files": ["*.java"],
      "options": {
        "tabWidth": 4,
        "useTabs": false,
        "printWidth": 120
      }
    }
  ],

  // 忽略文件
  "ignorePath": ".prettierignore"
}
