#!/usr/bin/env python3
"""Reproducibly build the Vietnamese syllable model; all downloads are build-time only.

python3 tools/build_vietnamese.py --download
python3 tools/build_vietnamese.py --check  # cached sources; compare committed assets

Sources and attribution: docs/vietnamese.md. Runtime requires no network.
"""
import argparse
from collections import Counter, defaultdict
import gzip
import hashlib
import json
from pathlib import Path
import re
import unicodedata
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
FREQUENCY_REV = "f8a65e6ddc17e0baa2e366a909986798d8dbe55b"
UD_REV = "c1a8853e9ba599e0c0825f5960a1d7cdd2712ea3"
SOURCES = {
    "frequency.txt": (
        f"https://raw.githubusercontent.com/hermitdave/FrequencyWords/{FREQUENCY_REV}/content/2018/vi/vi_50k.txt",
        "4d40d928ece7d813bb4328968ed8c32ccc4f08d9"),
    "train.conllu": (
        f"https://raw.githubusercontent.com/UniversalDependencies/UD_Vietnamese-VTB/{UD_REV}/vi_vtb-ud-train.conllu",
        "b9770becafcda80e7dd432151c19e65ed4fff852"),
    "dev.conllu": (
        f"https://raw.githubusercontent.com/UniversalDependencies/UD_Vietnamese-VTB/{UD_REV}/vi_vtb-ud-dev.conllu",
        "aa3e2b59e85c8c54c28ea9f8da814f1368b63f80"),
    "LICENSE.txt": (
        f"https://raw.githubusercontent.com/UniversalDependencies/UD_Vietnamese-VTB/{UD_REV}/LICENSE.txt",
        "410c7bb01820c06bc0d42b04c01687491ce2dc5c"),
}
VOWELS = "aàáảãạăằắẳẵặâầấẩẫậeèéẻẽẹêềếểễệiìíỉĩịoòóỏõọôồốổỗộơờớởỡợuùúủũụưừứửữựyỳýỷỹỵ"
ALPHABET = set("abcdefghijklmnopqrstuvwxyzđ" + VOWELS)
MAX_WORDS = 20000
CORPUS_SOURCES = {
    'tatoeba-v2023-04-12-vi.txt.gz': (
        'https://object.pouta.csc.fi/OPUS-Tatoeba/v2023-04-12/mono/vi.txt.gz',
        '3c4188d7d83870d9b684ed7d67c2c4381a2332e52021b05f3c11915f58e1f590', 'CC BY 2.0 FR'),
    'alt-v20191206-vi.txt.gz': (
        'https://object.pouta.csc.fi/OPUS-ALT/v20191206/mono/vi.txt.gz',
        '92783741025393bb4531243b746eba03f50fcfa22f9ba8aa3c494f7673a1a4f2', 'CC BY 4.0'),
}
MAX_PACKAGE_BYTES = 2_500_000


def normalise_sentence(text):
    return ' '.join(nfc(text).lower().split())


def sentence_key(text):
    # Ignore punctuation/case/spacing in overlap detection across source corpora.
    return ' '.join(word for run in segments(text) for word in run)


def clean_corpus_sentence(text):
    text = normalise_sentence(text)
    if re.search(r'https?://|www\.|[^\s@]+@[^\s@]+', text):
        return None
    words = [word for run in segments(text) for word in run]
    raw = text.split()
    invalid = sum(not valid(token.strip('.,!?;:()[]{}\"“”‘’…—–-')) for token in raw)
    if not 2 <= len(words) <= 30 or not raw or invalid / len(raw) > .2:
        return None
    tones = set(VOWELS) - set('aeiouyăâêôơư')
    if len(words) >= 4 and not any(c in tones for c in text):
        return None
    return text


def prepare_corpora(train_text, conversation, dev_text, tatoeba, alt):
    def unique(lines, filtered=False):
        by_key = {}
        for line in lines:
            text = clean_corpus_sentence(line) if filtered else normalise_sentence(line)
            if not text or text.startswith('#'):
                continue
            key = sentence_key(text)
            if key and (key not in by_key or text < by_key[key]):
                by_key[key] = text
        return by_key

    dev = unique(conllu_sentences(dev_text))
    chat = unique(tatoeba.splitlines(), filtered=True)
    held_chat = {k: v for k, v in chat.items() if int(hashlib.sha256(k.encode()).hexdigest(), 16) % 10 == 0}
    excluded = set(dev) | set(held_chat)
    candidates = {
        'authored': unique(conversation.splitlines()),
        'tatoeba': chat,
        'ud': unique(conllu_sentences(train_text)),
        'alt': unique(alt.splitlines(), filtered=True),
    }
    # One owner per normalised sentence: authored examples keep their explicit weight.
    training = {}
    seen = set(excluded)
    for name, source in candidates.items():
        training[name] = [source[k] for k in sorted(source) if k not in seen]
        seen.update(source)
    return {'training': training, 'held_out_news': [dev[k] for k in sorted(dev)],
            'held_out_chat': [held_chat[k] for k in sorted(held_chat)]}


def build_extended(base_words, corpora, tatoeba_weight, authored_weight=8):
    vocabulary = {line.split('\t')[0] for line in base_words.splitlines()}
    pairs, triples = defaultdict(Counter), defaultdict(Counter)
    totals, ends = Counter(), Counter()
    weights = {'ud': 1, 'alt': 1, 'tatoeba': tatoeba_weight, 'authored': authored_weight}
    for name, sentences in corpora['training'].items():
        weight = weights[name]
        for sentence in sentences:
            for run in segments(sentence):
                for i, word in enumerate(run):
                    if word not in vocabulary:
                        continue
                    totals[word] += weight
                    if i == len(run) - 1:
                        ends[word] += weight
                    if i and run[i - 1] in vocabulary:
                        pairs[run[i - 1]][word] += weight
                    if i >= 2 and run[i - 2] in vocabulary and run[i - 1] in vocabulary:
                        triples[(run[i - 2], run[i - 1])][word] += weight

    def rows(contexts, width, threshold):
        output = []
        for context, followers in sorted(contexts.items()):
            count = sum(followers.values())
            if count < threshold:
                continue
            prefix = context if isinstance(context, str) else '\t'.join(context)
            kept = sorted(followers.items(), key=lambda p: (-p[1], p[0]))[:width]
            output.append(f'{prefix}\t{count}' + ''.join(f'\t{w}\t{n}' for w, n in kept) + '\n')
        return ''.join(output)

    bigram_min, trigram_min = 3, 5
    while True:
        generated = {'words.txt': base_words, 'bigrams.txt': rows(pairs, 64, bigram_min),
                     'trigrams.txt': rows(triples, 24, trigram_min),
                     'ends.txt': ''.join(f'{w}\t{ends[w]}\t{n}\n' for w, n in sorted(totals.items()) if n >= 2)}
        # Leave room for license and provenance files in the final language pack.
        if sum(len(s.encode()) for s in generated.values()) <= MAX_PACKAGE_BYTES - 100_000:
            break
        bigram_min += 1
        trigram_min += 1
    return generated, {'weights': weights, 'bigram_min': bigram_min, 'trigram_min': trigram_min}


def corpus_experiments(cache, download, source, conversation, base_words):
    texts = {}
    for name, (url, expected, license_name) in CORPUS_SOURCES.items():
        path = cache / name
        if not path.exists() and download:
            cache.mkdir(parents=True, exist_ok=True)
            with urllib.request.urlopen(url, timeout=60) as response:
                data = response.read()
            if hashlib.sha256(data).hexdigest() != expected:
                raise ValueError(f'Corpus checksum mismatch: {name}')
            path.write_bytes(data)
        data = path.read_bytes()
        if hashlib.sha256(data).hexdigest() != expected:
            raise ValueError(f'Cached corpus checksum mismatch: {name}')
        texts[name] = gzip.decompress(data).decode('utf-8')
    corpora = prepare_corpora(source['train.conllu'], conversation, source['dev.conllu'],
                             texts['tatoeba-v2023-04-12-vi.txt.gz'], texts['alt-v20191206-vi.txt.gz'])
    root = ROOT / 'build/vietnamese'
    root.mkdir(parents=True, exist_ok=True)
    for domain in ('news', 'chat'):
        (root / f'held_out_{domain}.txt').write_text('\n'.join(corpora[f'held_out_{domain}']) + '\n', encoding='utf-8')
    metadata = {'sources': {name: {'url': url, 'sha256': checksum, 'license': license_name}
                            for name, (url, checksum, license_name) in CORPUS_SOURCES.items()},
                'training_sentences': {name: len(lines) for name, lines in corpora['training'].items()},
                'held_out': {d: len(corpora[f'held_out_{d}']) for d in ('news', 'chat')},
                'chat_split': 'sha256(normalised syllable sequence) modulo 10 == 0',
                'vocabulary': 'unchanged baseline vocabulary and frequency counts',
                'variants': {}}
    # The baseline uses the original UD/authored recipe after applying the same overlap exclusions.
    baseline, _ = build(source['frequency.txt'],
                        ''.join(f'# text = {s}\n' for s in corpora['training']['ud']),
                        '\n'.join(corpora['training']['authored']))
    baseline['words.txt'] = base_words
    baseline_dir = root / 'experiments/baseline'
    baseline_dir.mkdir(parents=True, exist_ok=True)
    for name, text in baseline.items():
        (baseline_dir / name).write_text(text, encoding='utf-8')
    variants = {'baseline': baseline}
    for name, weight, authored_weight in [('w2', 2, 8), ('w4', 4, 8), ('w8', 8, 8), ('w4a32', 4, 32)]:
        generated, policy = build_extended(base_words, corpora, weight, authored_weight)
        variants[name] = generated
        out = root / 'experiments' / name
        out.mkdir(parents=True, exist_ok=True)
        for filename, text in generated.items():
            (out / filename).write_text(text, encoding='utf-8')
        metadata['variants'][name] = dict(policy, model_bytes=sum(len(t.encode()) for t in generated.values()))
    (root / 'experiments/sources.json').write_text(json.dumps(metadata, ensure_ascii=False, indent=2, sort_keys=True) + '\n', encoding='utf-8')
    return variants, metadata


def select_model(baseline, variants, recipe):
    """Promote only measured models, preserving the pinned vocabulary and caller state."""
    if recipe not in ('baseline', 'w4a32'):
        raise ValueError(f'Unapproved corpus recipe: {recipe}')
    selected = dict(baseline if recipe == 'baseline' else variants[recipe])
    if selected['words.txt'] != baseline['words.txt']:
        raise ValueError('A corpus recipe must preserve the fixed vocabulary')
    if sum(len(text.encode('utf-8')) for text in selected.values()) > MAX_PACKAGE_BYTES - 100_000:
        raise ValueError('Selected model exceeds its package budget')
    return selected


def nfc(text):
    return unicodedata.normalize("NFC", text)


def valid(word):
    return 1 <= len(word) <= 24 and all(c in ALPHABET for c in word)


def segments(text):
    """Space-separated Vietnamese syllables; punctuation/digits break context."""
    # Keep every non-space token, including numbers, to prevent pairs across them.
    tokens = re.findall(r"[^\W\d_]+|\d+|[^\w\s]|_", nfc(text).lower())
    run = []
    for token in tokens:
        if valid(token):
            run.append(token)
        elif run:
            yield run
            run = []
    if run:
        yield run


def conllu_sentences(text):
    for line in text.splitlines():
        if line.startswith("# text ="):
            yield nfc(line.partition("=")[2].strip())


def build(freq_text, train_text, conversation):
    frequencies = Counter()
    for line in freq_text.splitlines():
        parts = line.split()
        if len(parts) != 2:
            continue
        word = nfc(parts[0]).lower()
        if valid(word) and parts[1].isdigit() and int(parts[1]) >= 3:
            frequencies[word] += int(parts[1])
    train = list(dict.fromkeys(conllu_sentences(train_text)))
    examples = [nfc(line.strip()) for line in conversation.splitlines()
                if line.strip() and not line.startswith("#")]
    weighted = [(s, 1) for s in train] + [(s, 32) for s in examples]
    # Add vocabulary from training only. Development text never contributes counts.
    for sentence, weight in weighted:
        for run in segments(sentence):
            for word in run:
                frequencies[word] += weight
    ranked = sorted(frequencies.items(), key=lambda p: (-p[1], p[0]))[:MAX_WORDS]
    vocabulary = {w for w, _ in ranked}
    pairs, triples = defaultdict(Counter), defaultdict(Counter)
    total, ends = Counter(), Counter()
    for sentence, weight in weighted:
        for run in segments(sentence):
            for i, word in enumerate(run):
                if word not in vocabulary:
                    continue
                total[word] += weight
                if i == len(run) - 1:
                    ends[word] += weight
                if i and run[i - 1] in vocabulary:
                    pairs[run[i - 1]][word] += weight
                if i >= 2 and run[i - 2] in vocabulary and run[i - 1] in vocabulary:
                    triples[(run[i - 2], run[i - 1])][word] += weight
    words = "".join(f"{w}\t{count}\n" for w, count in ranked)

    def rows(contexts, width):
        result = []
        for context, followers in sorted(contexts.items()):
            count = sum(followers.values())
            if count < 2:
                continue
            prefix = context if isinstance(context, str) else "\t".join(context)
            kept = sorted(followers.items(), key=lambda p: (-p[1], p[0]))[:width]
            result.append(f"{prefix}\t{count}" + "".join(f"\t{w}\t{n}" for w, n in kept) + "\n")
        return "".join(result)

    return {
        "words.txt": words,
        "bigrams.txt": rows(pairs, 64),
        "trigrams.txt": rows(triples, 24),
        "ends.txt": "".join(f"{w}\t{ends[w]}\t{count}\n" for w, count in sorted(total.items()) if count >= 2),
    }, train


def read_sources(cache, download):
    result = {}
    for name, (url, expected) in SOURCES.items():
        path = cache / name
        if not path.exists() and download:
            cache.mkdir(parents=True, exist_ok=True)
            with urllib.request.urlopen(url, timeout=60) as response:
                data = response.read()
            # Immutable Git blob identity verifies both version and complete download.
            actual = hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()
            if actual != expected:
                raise ValueError(f"Source identity mismatch: {name}")
            path.write_bytes(data)
        data = path.read_bytes()
        actual = hashlib.sha1(b"blob " + str(len(data)).encode() + b"\0" + data).hexdigest()
        if actual != expected:
            raise ValueError(f"Cached source identity mismatch: {name}")
        result[name] = data.decode("utf-8")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--download", action="store_true")
    parser.add_argument("--check", action="store_true")
    parser.add_argument('--corpus-experiment', action='store_true', help='Also prepare comparison variants and held-out corpora; --recipe selects the app model')
    parser.add_argument('--recipe', choices=('baseline', 'w4a32'), default='w4a32', help='Corpus recipe bundled in the app; enforced against benchmark and input gates in CI')
    parser.add_argument("--cache", type=Path, default=ROOT / "build/vietnamese/sources")
    args = parser.parse_args()
    source = read_sources(args.cache, args.download)
    conversation = (ROOT / "tools/data/vi_conversation.txt").read_text(encoding="utf-8")
    generated, train = build(source["frequency.txt"], source["train.conllu"], conversation)
    metadata = None
    if args.corpus_experiment or args.recipe != 'baseline':
        variants, metadata = corpus_experiments(args.cache, args.download, source, conversation, generated['words.txt'])
        generated = select_model(generated, variants, args.recipe)
    generated["LICENSE-CC-BY-SA-4.0.txt"] = source["LICENSE.txt"]
    if args.recipe != 'baseline':
        generated['CORPUS-ATTRIBUTION.md'] = (
            '# Vietnamese corpus attribution\n\n'
            'Keyline statistical language data, adapted under CC BY-SA 4.0.\n'
            'Source sentences are not distributed in this package.\n\n'
            '- Tatoeba community contributors, via OPUS Tatoeba v2023-04-12. '
            'CC BY 2.0 FR: https://creativecommons.org/licenses/by/2.0/fr/\n'
            '  Corpus: https://opus.nlpl.eu/Tatoeba.php ; original: https://tatoeba.org/\n'
            '- Asian Language Treebank project contributors (ALT, Wikinews), via OPUS ALT v20191206. '
            'CC BY 4.0: https://creativecommons.org/licenses/by/4.0/\n'
            '  Corpus: https://opus.nlpl.eu/ALT.php ; original: https://www2.nict.go.jp/astrec-att/member/mutiyama/ALT/\n\n'
            'Changes: NFC/lowercase, noise filtering, sentence deduplication, deterministic held-out split, '
            'weighted syllable bigram/trigram counting and bounded follower lists. '
            'Exact compressed-source URLs/checksums and weights are in sources.json. '
            'FrequencyWords/OpenSubtitles and UD Vietnamese VTB attribution: see docs/vietnamese.md in the Keyline source.\n'
        )
    generated["sources.json"] = json.dumps({
        "license": "CC-BY-SA-4.0",
        "sources": {name: {"url": url, "git_blob": blob} for name, (url, blob) in SOURCES.items()},
        "training_sentences": len(train),
        "conversation_weight": 32,
        "recipe": args.recipe,
        "corpus": metadata if args.recipe != 'baseline' else None,
        "token_unit": "space-separated syllable; punctuation breaks context",
        "note": "Development sentences are used only for evaluation. FrequencyWords is pretrained subtitle data.",
    }, ensure_ascii=False, indent=2, sort_keys=True) + "\n"
    out = ROOT / "app/src/main/assets/vi"
    out.mkdir(parents=True, exist_ok=True)
    for name, text in generated.items():
        path = out / name
        if args.check:
            if not path.exists() or path.read_bytes() != text.encode("utf-8"):
                raise ValueError(f"Generated data differs: {path.relative_to(ROOT)}")
        else:
            path.write_bytes(text.encode("utf-8"))
    # Exact duplicate sentences are excluded even if the upstream split contains them.
    trained = {nfc(s).lower() for s in train}
    trained.update(nfc(s.strip()).lower() for s in conversation.splitlines() if s.strip() and not s.startswith("#"))
    heldout = list(dict.fromkeys(s for s in conllu_sentences(source["dev.conllu"])
                                if nfc(s).lower() not in trained))
    heldout_path = ROOT / "build/vietnamese/held_out.txt"
    heldout_path.parent.mkdir(parents=True, exist_ok=True)
    heldout_path.write_text("\n".join(heldout) + "\n", encoding="utf-8")
    print(json.dumps({"vocabulary": len(generated["words.txt"].splitlines()),
                      "bigrams": len(generated["bigrams.txt"].splitlines()),
                      "trigrams": len(generated["trigrams.txt"].splitlines()),
                      "held_out_sentences": len(heldout)}, ensure_ascii=False))


if __name__ == "__main__":
    main()
