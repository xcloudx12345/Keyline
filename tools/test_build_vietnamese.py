"""Data pipeline invariants, independent of network and Android."""
import unittest
from unittest import mock
import tempfile
from pathlib import Path
import gzip
import hashlib
import build_vietnamese as pipeline
from build_vietnamese import build, segments, nfc


class VietnameseDataTest(unittest.TestCase):
    def test_experiment_provenance_keeps_each_recipe_name_and_policy(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            cache = root / 'cache'
            cache.mkdir()
            sources = {}
            for name in pipeline.CORPUS_SOURCES:
                data = gzip.compress('Tôi đang học.\nXin chào bạn.\n'.encode(), mtime=0)
                (cache / name).write_bytes(data)
                sources[name] = ('unused-in-this-offline-fixture', hashlib.sha256(data).hexdigest(), 'fixture')
            source = {'frequency.txt': 'tôi 100\nđang 100\nhọc 100\nxin 100\nchào 100\nbạn 100\n',
                      'train.conllu': '# text = Tôi đang học.\n', 'dev.conllu': ''}
            words, _ = build(source['frequency.txt'], source['train.conllu'], 'Xin chào bạn.')
            with mock.patch.object(pipeline, 'ROOT', root), mock.patch.object(pipeline, 'CORPUS_SOURCES', sources):
                variants, metadata = pipeline.corpus_experiments(cache, False, source, 'Xin chào bạn.', words['words.txt'])
            self.assertEqual({'w2', 'w4', 'w8', 'w4a32'}, set(metadata['variants']))
            for name, policy in metadata['variants'].items():
                self.assertEqual(sum(len(t.encode()) for t in variants[name].values()), policy['model_bytes'])
                self.assertEqual(32 if name == 'w4a32' else 8, policy['weights']['authored'])
                self.assertEqual(4 if name == 'w4a32' else int(name[1:]), policy['weights']['tatoeba'])

    def test_promotion_preserves_vocabulary_and_does_not_mutate_baseline(self):
        baseline = {'words.txt': 'tôi\t100\n', 'bigrams.txt': 'old', 'trigrams.txt': '', 'ends.txt': ''}
        selected = dict(baseline, **{'bigrams.txt': 'measured'})
        result = pipeline.select_model(baseline, {'w4a32': selected}, 'w4a32')
        self.assertEqual('measured', result['bigrams.txt'])
        self.assertEqual('old', baseline['bigrams.txt'])
        result['bigrams.txt'] = 'other'
        self.assertEqual('measured', selected['bigrams.txt'])

    def test_promotion_rejects_unmeasured_recipe_and_vocabulary_changes(self):
        baseline = {'words.txt': 'tôi\t100\n'}
        with self.assertRaises(ValueError):
            pipeline.select_model(baseline, {}, 'w8')
        with self.assertRaises(ValueError):
            pipeline.select_model(baseline, {'w4a32': {'words.txt': 'changed'}}, 'w4a32')

    def prepare(self, **kwargs):
        fn = getattr(pipeline, 'prepare_corpora', None)
        self.assertIsNotNone(fn, 'Corpus preparation must separate evaluation before training')
        return fn(**kwargs)

    def test_new_corpora_filter_noise_and_normalise_deduplicates(self):
        data = self.prepare(train_text='', conversation='', dev_text='', alt='',
                            tatoeba='Tôi đang học.\nTo\u0302i đang học.\n'
                                    'xin chao ban nhe\n'
                                    'tôi xem https://example.com ngay\n'
                                    'tôi gửi a@example.com nhé\n'
                                    'tôi 123 456 789\n' +
                                    ' '.join(['tôi'] * 31) + '\n')
        all_chat = data['training']['tatoeba'] + data['held_out_chat']
        self.assertEqual(['tôi đang học.'], all_chat)

    def test_chat_split_is_stable_and_training_excludes_both_evaluation_domains(self):
        sentences = [f'tôi đang đọc chữ {word} nhé.' for word in
                     ['một', 'hai', 'ba', 'bốn', 'năm', 'sáu', 'bảy', 'tám', 'chín', 'mười',
                      'đỏ', 'xanh', 'vàng', 'tím', 'trắng', 'đen', 'nâu', 'hồng', 'cam', 'bạc',
                      'nhà', 'cửa', 'bàn', 'ghế', 'sách', 'vở', 'bút', 'thước', 'áo', 'quần']]
        kwargs = dict(train_text='# text = Bản tin hôm nay.\n', conversation='Bản tin hôm nay.\n',
                      dev_text='# text = Bản tin hôm nay.\n', tatoeba='\n'.join(sentences),
                      alt='\n'.join(sentences + ['Bản tin hôm nay.']))
        first = self.prepare(**kwargs)
        second = self.prepare(**dict(kwargs, tatoeba='\n'.join(reversed(sentences))))
        self.assertTrue(first['held_out_chat'], 'fixture must exercise held-out split')
        self.assertEqual(first, second)
        trained = {s.rstrip('.') for source in first['training'].values() for s in source}
        self.assertFalse(trained.intersection(s.rstrip('.') for s in first['held_out_chat']))
        self.assertNotIn('bản tin hôm nay', trained)
        flattened = [s for source in first['training'].values() for s in source]
        self.assertEqual(len(flattened), len(set(flattened)))

    def test_nfc_and_d_stroke(self):
        self.assertEqual([["tôi", "đang", "học"]], list(segments("to\u0302i đang học")))

    def test_punctuation_numbers_and_foreign_script_break_context(self):
        self.assertEqual([["xin"], ["chào"], ["bạn"], ["nhé"]],
                         list(segments("xin, chào 123 bạn 中文 nhé")))

    def test_train_text_is_syllabic_and_deterministic(self):
        frequency = "tôi 100\nđi 50\năn 40\ncơm 30\ninvalid- 100\n"
        train = "# text = Tôi đi ăn cơm.\n# text = Tôi đi ăn cơm.\n"
        a, sentences = build(frequency, train, "Tôi đi ăn cơm.\n")
        b, _ = build(frequency, train, "Tôi đi ăn cơm.\n")
        self.assertEqual(a, b)
        self.assertEqual(1, len(sentences))
        self.assertIn("tôi\t33\tđi\t33\n", a["bigrams.txt"])
        self.assertIn("tôi\tđi\t33\tăn\t33\n", a["trigrams.txt"])
        self.assertNotIn("invalid-", a["words.txt"])
        self.assertEqual(nfc(a["words.txt"]), a["words.txt"])

    def test_no_pairs_cross_sentence_or_punctuation(self):
        generated, _ = build("xin 100\nchào 100\n", "# text = xin. chào\n", "")
        self.assertEqual("", generated["bigrams.txt"])


if __name__ == "__main__":
    unittest.main()
