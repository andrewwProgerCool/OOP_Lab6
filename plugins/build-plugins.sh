#!/bin/sh
set -eu

ROOT_DIR=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
PLUGINS_DIR="$ROOT_DIR/plugins"
MAIN_OUTPUT_DIR="$ROOT_DIR/out"

if [ ! -d "$MAIN_OUTPUT_DIR" ]; then
    echo "Compile the main application to '$MAIN_OUTPUT_DIR' before building plugins." >&2
    exit 1
fi

find "$PLUGINS_DIR" -mindepth 1 -maxdepth 1 -type d | sort | while IFS= read -r plugin_dir; do
    src_dir="$plugin_dir/src"
    resources_dir="$plugin_dir/resources"
    build_dir="$plugin_dir/build"
    classes_dir="$build_dir/classes"
    sources_file="$build_dir/sources.list"
    jar_file="$build_dir/$(basename "$plugin_dir").jar"

    if [ ! -d "$src_dir" ]; then
        continue
    fi

    rm -rf "$classes_dir"
    mkdir -p "$classes_dir"
    find "$src_dir" -name '*.java' -print | sort > "$sources_file"

    if [ ! -s "$sources_file" ]; then
        continue
    fi

    javac -cp "$MAIN_OUTPUT_DIR" -d "$classes_dir" @"$sources_file"

    if [ -d "$resources_dir" ]; then
        jar --create --file "$jar_file" -C "$classes_dir" . -C "$resources_dir" .
    else
        jar --create --file "$jar_file" -C "$classes_dir" .
    fi

    echo "Built plugin: $jar_file"
done
