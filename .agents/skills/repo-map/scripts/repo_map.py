import os
import sys
import re
import argparse

# Standard directories to exclude
EXCLUDE_DIRS = {
    '.git', 'node_modules', '__pycache__', 'venv', '.venv', 
    'build', 'dist', 'target', 'bin', 'obj', '.idea', '.vscode', 
    '.gemini', 'eggs', 'bower_components'
}

# Non-code or binary file extensions to exclude
EXCLUDE_EXTS = {
    '.pyc', '.pyo', '.pyd', '.db', '.png', '.jpg', '.jpeg', '.gif', 
    '.ico', '.mp3', '.mp4', '.zip', '.tar', '.gz', '.7z', '.pdf', 
    '.exe', '.dll', '.so', '.dylib', '.woff', '.woff2', '.eot', 
    '.ttf', '.svg', '.class', '.o', '.a', '.wav'
}

# Standard lock files/dependency files to exclude
EXCLUDE_FILES = {
    'package-lock.json', 'yarn.lock', 'pnpm-lock.yaml', 'composer.lock', 
    'Cargo.lock', 'Gemfile.lock', 'poetry.lock', 'mix.lock'
}

# Languages and their top-level symbol matching regexes
LANGUAGE_REGEXES = {
    '.py': [
        (re.compile(r'^\s*class\s+([a-zA-Z0-9_]+)'), 'class'),
        (re.compile(r'^\s*def\s+([a-zA-Z0-9_]+)'), 'def')
    ],
    '.js': [
        (re.compile(r'^\s*(?:export\s+)?(?:default\s+)?class\s+([a-zA-Z0-9_]+)'), 'class'),
        (re.compile(r'^\s*(?:export\s+)?(?:default\s+)?function\s+([a-zA-Z0-9_]+)'), 'function'),
        (re.compile(r'^\s*(?:export\s+)?(?:const|let|var)\s+([a-zA-Z0-9_]+)\s*=\s*(?:\([^)]*\)|[a-zA-Z0-9_]+)\s*=>'), 'const')
    ],
    '.ts': [
        (re.compile(r'^\s*(?:export\s+)?(?:default\s+)?class\s+([a-zA-Z0-9_]+)'), 'class'),
        (re.compile(r'^\s*(?:export\s+)?(?:default\s+)?function\s+([a-zA-Z0-9_]+)'), 'function'),
        (re.compile(r'^\s*(?:export\s+)?interface\s+([a-zA-Z0-9_]+)'), 'interface'),
        (re.compile(r'^\s*(?:export\s+)?type\s+([a-zA-Z0-9_]+)'), 'type'),
        (re.compile(r'^\s*(?:export\s+)?enum\s+([a-zA-Z0-9_]+)'), 'enum'),
        (re.compile(r'^\s*(?:export\s+)?(?:const|let|var)\s+([a-zA-Z0-9_]+)\s*=\s*(?:\([^)]*\)|[a-zA-Z0-9_]+)\s*=>'), 'const')
    ],
    '.go': [
        (re.compile(r'^func\s+(?:\([^)]*\)\s+)?([a-zA-Z0-9_]+)'), 'func'),
        (re.compile(r'^type\s+([a-zA-Z0-9_]+)'), 'type')
    ],
    '.rs': [
        (re.compile(r'^\s*(?:pub\s+)?(?:async\s+)?fn\s+([a-zA-Z0-9_]+)'), 'fn'),
        (re.compile(r'^\s*(?:pub\s+)?struct\s+([a-zA-Z0-9_]+)'), 'struct'),
        (re.compile(r'^\s*(?:pub\s+)?enum\s+([a-zA-Z0-9_]+)'), 'enum'),
        (re.compile(r'^\s*(?:pub\s+)?trait\s+([a-zA-Z0-9_]+)'), 'trait'),
        (re.compile(r'^\s*(?:pub\s+)?impl(?:\s+<.*>)?\s+([a-zA-Z0-9_]+)'), 'impl')
    ],
    '.rb': [
        (re.compile(r'^\s*class\s+([a-zA-Z0-9_:]+)'), 'class'),
        (re.compile(r'^\s*module\s+([a-zA-Z0-9_:]+)'), 'module'),
        (re.compile(r'^\s*def\s+([a-zA-Z0-9_!?.]+)'), 'def')
    ],
    '.php': [
        (re.compile(r'^\s*(?:abstract\s+)?class\s+([a-zA-Z0-9_]+)'), 'class'),
        (re.compile(r'^\s*interface\s+([a-zA-Z0-9_]+)'), 'interface'),
        (re.compile(r'^\s*(?:public|private|protected)?\s*(?:static\s+)?function\s+([a-zA-Z0-9_]+)'), 'function')
    ],
    '.java': [
        (re.compile(r'^\s*(?:public|protected|private)?\s*(?:static|abstract|final|sealed)?\s*class\s+([a-zA-Z0-9_]+)'), 'class'),
        (re.compile(r'^\s*(?:public|protected|private)?\s*(?:static|abstract|final|sealed)?\s*interface\s+([a-zA-Z0-9_]+)'), 'interface'),
        (re.compile(r'^\s*(?:public|protected|private)?\s*(?:static|abstract|final|sealed)?\s*enum\s+([a-zA-Z0-9_]+)'), 'enum')
    ],
    '.cs': [
        (re.compile(r'^\s*(?:public|protected|private|internal)?\s*(?:static|abstract|sealed|partial)?\s*class\s+([a-zA-Z0-9_]+)'), 'class'),
        (re.compile(r'^\s*(?:public|protected|private|internal)?\s*(?:static|abstract|sealed|partial)?\s*interface\s+([a-zA-Z0-9_]+)'), 'interface'),
        (re.compile(r'^\s*(?:public|protected|private|internal)?\s*(?:static|abstract|sealed|partial)?\s*struct\s+([a-zA-Z0-9_]+)'), 'struct'),
        (re.compile(r'^\s*(?:public|protected|private|internal)?\s*enum\s+([a-zA-Z0-9_]+)'), 'enum')
    ],
    '.cpp': [
        (re.compile(r'^\s*(?:class|struct)\s+([a-zA-Z0-9_]+)'), 'class/struct'),
        (re.compile(r'^\s*namespace\s+([a-zA-Z0-9_]+)'), 'namespace'),
        (re.compile(r'^\s*(?:[a-zA-Z0-9_]+::)?[a-zA-Z0-9_]+\s+([a-zA-Z0-9_]+)\([^)]*\)\s*(?:const)?\s*\{'), 'fn')
    ],
    '.c': [
        (re.compile(r'^\s*(?:struct)\s+([a-zA-Z0-9_]+)'), 'struct'),
        (re.compile(r'^\s*[a-zA-Z0-9_]+\s+([a-zA-Z0-9_]+)\([^)]*\)\s*\{'), 'fn')
    ]
}

def get_file_info(file_path, max_symbols):
    ext = os.path.splitext(file_path)[1].lower()
    try:
        with open(file_path, 'r', encoding='utf-8', errors='ignore') as f:
            content = f.read()
    except Exception:
        return None

    lines = content.splitlines()
    line_count = len(lines)
    symbols = []

    # Map extension aliases
    regex_key = ext
    if ext == '.tsx':
        regex_key = '.ts'
    elif ext == '.jsx':
        regex_key = '.js'
    elif ext in ('.hpp', '.h'):
        regex_key = '.cpp'

    regexes = LANGUAGE_REGEXES.get(regex_key)
    if regexes:
        for line in lines:
            for pattern, sym_type in regexes:
                match = pattern.match(line)
                if match:
                    sym_name = match.group(1).strip()
                    symbols.append((sym_name, sym_type))
                    break

    return {
        'lines': line_count,
        'symbols': symbols,
        'size': len(content)
    }

def is_file_info(node):
    return isinstance(node, dict) and 'lines' in node and 'symbols' in node

def render_tree(node, name, prefix="", is_last=True, max_symbols=8, is_root=False):
    lines = []
    connector = "└── " if is_last else "├── "

    if is_root:
        lines.append(name + "/")
        child_prefix = ""
    else:
        if is_file_info(node):
            line_count = node['lines']
            lines.append(f"{prefix}{connector}{name} ({line_count} lines)")
            child_prefix = prefix + ("    " if is_last else "│   ")
            symbols = node['symbols']
            if symbols:
                shown_symbols = symbols[:max_symbols]
                for sym_name, sym_type in shown_symbols:
                    lines.append(f"{child_prefix}    {sym_type} {sym_name}")
                if len(symbols) > max_symbols:
                    lines.append(f"{child_prefix}    ... ({len(symbols) - max_symbols} more symbols)")
            return lines
        else:
            lines.append(f"{prefix}{connector}{name}/")
            child_prefix = prefix + ("    " if is_last else "│   ")

    if isinstance(node, dict):
        keys = sorted(node.keys())
        for i, key in enumerate(keys):
            last_child = (i == len(keys) - 1)
            lines.extend(render_tree(node[key], key, child_prefix, last_child, max_symbols, is_root=False))
    return lines

def main():
    try:
        sys.stdout.reconfigure(encoding='utf-8', errors='replace')
    except Exception:
        try:
            sys.stdout.reconfigure(errors='replace')
        except Exception:
            pass

    parser = argparse.ArgumentParser(description="Generate a deterministic repository map.")
    parser.add_argument("directory", nargs="?", default=".", help="Directory to map")
    parser.add_argument("--max-files", type=int, default=400, help="Maximum files to include in map")
    parser.add_argument("--max-symbols", type=int, default=8, help="Maximum symbols to display per file")
    args = parser.parse_args()

    target_dir = os.path.abspath(args.directory)
    if not os.path.exists(target_dir):
        print(f"Error: Directory '{args.directory}' does not exist.", file=sys.stderr)
        sys.exit(1)

    candidate_files = []
    for root, dirs, files in os.walk(target_dir):
        # Sort in-place for determinism
        dirs.sort()
        files.sort()

        # Prune hidden & excluded directories
        dirs[:] = [d for d in dirs if d not in EXCLUDE_DIRS and not d.startswith('.')]

        for file in files:
            if file.startswith('.') and file not in ('.gitignore', '.env'):
                continue
            if file in EXCLUDE_FILES:
                continue
            ext = os.path.splitext(file)[1].lower()
            if ext in EXCLUDE_EXTS:
                continue

            file_path = os.path.join(root, file)
            try:
                size = os.path.getsize(file_path)
                if size > 1024 * 1024:  # Skip files larger than 1MB
                    continue
            except OSError:
                continue

            candidate_files.append(file_path)

    # Perform truncation if needed
    original_count = len(candidate_files)
    truncated = False
    if original_count > args.max_files:
        candidate_files = candidate_files[:args.max_files]
        truncated = True

    total_candidate_chars = 0
    total_candidate_lines = 0
    file_datas = {}

    for file_path in candidate_files:
        info = get_file_info(file_path, args.max_symbols)
        if info is not None:
            file_datas[file_path] = info
            total_candidate_chars += info['size']
            total_candidate_lines += info['lines']

    # Build the tree structure
    tree = {}
    for file_path in candidate_files:
        info = file_datas.get(file_path)
        if info is None:
            continue
        rel_path = os.path.relpath(file_path, target_dir)
        parts = rel_path.split(os.sep)

        current = tree
        for part in parts[:-1]:
            if part not in current:
                current[part] = {}
            current = current[part]
        current[parts[-1]] = info

    # Determine tree root name
    root_name = os.path.basename(target_dir)
    if not root_name:
        root_name = target_dir

    # Render tree
    tree_lines = render_tree(tree, root_name, prefix="", is_last=True, max_symbols=args.max_symbols, is_root=True)
    map_text = "\n".join(tree_lines) + "\n"

    # Token/size math
    map_chars = len(map_text)
    percentage = (map_chars / total_candidate_chars * 100) if total_candidate_chars > 0 else 0.0

    # Print header in requested format:
    # # Repo Map: [path] — [N] files, map ≈ [X]% of reading everything
    rel_display_path = os.path.relpath(target_dir, os.getcwd())
    if rel_display_path == ".":
        rel_display_path = os.path.basename(target_dir) or target_dir
    # Replace backslashes for standard Unix style display
    rel_display_path = rel_display_path.replace("\\", "/")

    print(f"# Repo Map: {rel_display_path} — {len(file_datas)} files, map ≈ {percentage:.1f}% of reading everything")
    print()
    print(map_text, end="")

    if truncated:
        print(f"\n[Warning: Map truncated. Only displaying first {args.max_files} of {original_count} files. Use --max-files to increase.]")

if __name__ == '__main__':
    main()
