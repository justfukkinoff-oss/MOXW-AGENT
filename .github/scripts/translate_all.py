import os
from openai import OpenAI

# Configured via GitHub Actions environment variables
client = OpenAI(
    api_key=os.environ["LLM_API_KEY"],
    base_url=os.environ["LLM_BASE_URL"],
)
MODEL = os.environ["LLM_MODEL"]

IGNORE_DIRS = {".git", ".github", "node_modules", "venv", "__pycache__", "dist", "build"}
IGNORE_EXTS = {
    ".png", ".jpg", ".jpeg", ".gif", ".ico", ".svg", ".webp",
    ".pdf", ".zip", ".tar", ".gz", ".exe", ".dll", ".so", ".bin",
    ".mp4", ".mp3", ".wav", ".woff", ".woff2", ".ttf", ".eot", ".lock"
}

def translate_text(content: str, filepath: str) -> str:
    response = client.chat.completions.create(
        model=MODEL,
        messages=[
            {
                "role": "system",
                "content": (
                    "You are a precise technical translator. Translate all human-readable text "
                    "(comments, strings, documentation, markdown) in the provided file into English. "
                    "Do NOT alter code syntax, variable names, keys, formatting, or indentation. "
                    "If the file is already completely in English, return it completely unchanged. "
                    "Output ONLY the raw file content without markdown code fences."
                ),
            },
            {"role": "user", "content": f"File: {filepath}\n\n{content}"},
        ],
        temperature=0.0,
    )
    return response.choices[0].message.content

def main():
    for root, dirs, files in os.walk("."):
        dirs[:] = [d for d in dirs if d not in IGNORE_DIRS]

        for file in files:
            ext = os.path.splitext(file)[1].lower()
            if ext in IGNORE_EXTS:
                continue

            filepath = os.path.join(root, file)
            try:
                with open(filepath, "r", encoding="utf-8") as f:
                    original = f.read()

                if not original.strip():
                    continue

                print(f"Translating with {MODEL}: {filepath}")
                translated = translate_text(original, filepath)

                if translated and translated.strip() != original.strip():
                    with open(filepath, "w", encoding="utf-8") as f:
                        f.write(translated + "\n")
            except UnicodeDecodeError:
                print(f"Skipping non-UTF8/binary file: {filepath}")
            except Exception as e:
                print(f"Error processing {filepath}: {e}")

if __name__ == "__main__":
    main()
