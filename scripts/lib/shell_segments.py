"""Split a shell command into simple commands, for the PreToolUse hooks in scripts/.

A hook judges a command by the program each segment runs, never by a substring anywhere in the
line: `pgrep -fl "e2e run"` runs pgrep, and a quoted `;` or `|` does not start a new segment.
"""

import re
import shlex

_SEPARATOR = re.compile(r"^[;&|()\n]+$")
_ASSIGNMENT = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*=")
# Words that run the command after them: `time npx e2e run`, `env FOO=1 adb ...`.
_WRAPPERS = {"time", "env", "command", "exec", "nohup", "sudo"}


_HEREDOC = re.compile(r"(?<!<)<<(-?)[ \t]*(['\"]?)([A-Za-z0-9_.-]+)\2")


def strip_heredocs(command):
    """The command without heredoc bodies: `cat > f <<EOF` ... `EOF` is text, not commands."""
    out, pending = [], []
    for line in command.split("\n"):
        if pending:
            strip_tabs, delimiter = pending[0]
            if (line.lstrip("\t") if strip_tabs else line) == delimiter:
                pending.pop(0)
            continue
        out.append(line)
        pending = [(dash == "-", word) for dash, _, word in _HEREDOC.findall(line)]
    return "\n".join(out)


def segments(command):
    """Token lists, one per simple command, split on ; & && || | ( ) and newlines."""
    command = strip_heredocs(command)
    lexer = shlex.shlex(command, posix=True, punctuation_chars=";&|()\n")
    lexer.whitespace = " \t\r"
    lexer.whitespace_split = True
    lexer.commenters = ""
    try:
        tokens = list(lexer)
    except ValueError:
        # Unbalanced quotes: fall back to a plain split so the hook still judges something.
        tokens = []
        for part in re.split(r"(;|&&|\|\||\||\n)", command):
            tokens.extend([part] if _SEPARATOR.match(part or "x") else part.split())
    out, current = [], []
    for token in tokens:
        if _SEPARATOR.match(token):
            if current:
                out.append(current)
            current = []
        else:
            current.append(token)
    if current:
        out.append(current)
    return out


def program(tokens):
    """(env, argv): the leading VAR=value words of a segment, and the command after them."""
    env, i = {}, 0
    while i < len(tokens):
        token = tokens[i]
        if _ASSIGNMENT.match(token):
            name, _, value = token.partition("=")
            env[name] = value
        elif token in _WRAPPERS:
            pass
        else:
            break
        i += 1
    return env, tokens[i:]


def basename(word):
    return word.rsplit("/", 1)[-1]
