# Plugins

Plugin JAR files are loaded dynamically from this folder by `app.Main`.

Build all plugin modules after compiling the base application:

```bash
javac -d out $(find src -name '*.java' -print)
sh plugins/build-plugins.sh
```

Each plugin is stored in its own subdirectory and follows this structure:

- `src/` - plugin source code
- `resources/META-INF/services/...` - ServiceLoader registration (`app.plugin.MediaPlugin` or legacy contract)
- `build/` - generated classes and JAR file

Current plugin modules:

- `comic-book-plugin`
- `item-count-plugin`
- `checksum-plugin`
- `friend-legacy-plugin` (teammate variant-3 encryption plugin loaded through adapter)
