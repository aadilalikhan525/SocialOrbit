import { useState } from 'react';
import { Sparkles, Copy, Check, Send, AlertCircle, Loader2 } from 'lucide-react';
import { Modal } from './Modal';
import { aiApi } from '../api/aiApi';

export function AiAssistantModal({ isOpen, onClose, onApplyToPost }) {
  const [prompt, setPrompt] = useState('');
  const [tone, setTone] = useState('Professional');
  const [generatedCaption, setGeneratedCaption] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState(null);
  const [copied, setCopied] = useState(false);

  const tones = ['Professional', 'Casual', 'Engaging', 'Educational', 'Witty'];

  const handleGenerate = async (e) => {
    e.preventDefault();
    if (!prompt.trim()) return;

    setIsLoading(true);
    setError(null);
    setCopied(false);

    try {
      const response = await aiApi.generateCaption(prompt.trim(), tone);
      if (response && response.caption) {
        setGeneratedCaption(response.caption);
      } else {
        throw new Error('AI engine did not return a caption.');
      }
    } catch (err) {
      setError(
        err.message ||
          'Failed to contact Gemini AI. Verify GEMINI_API_KEY in backend environment.'
      );
    } finally {
      setIsLoading(false);
    }
  };

  const handleCopy = () => {
    if (!generatedCaption) return;
    navigator.clipboard.writeText(generatedCaption);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const handleApply = () => {
    if (!generatedCaption) return;
    onApplyToPost(generatedCaption);
    onClose();
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} title="Gemini AI Social Assistant">
      <div className="ai-modal-content">
        <form onSubmit={handleGenerate} className="ai-form">
          <div className="form-group">
            <label htmlFor="quickPrompt" className="form-label">
              Topic or Key Message
            </label>
            <textarea
              id="quickPrompt"
              rows={3}
              className="form-textarea"
              placeholder="e.g. Announcing new feature release with improved speed..."
              value={prompt}
              onChange={(e) => setPrompt(e.target.value)}
              required
            />
          </div>

          <div className="form-group">
            <label className="form-label">Tone</label>
            <select
              className="form-select"
              value={tone}
              onChange={(e) => setTone(e.target.value)}
            >
              {tones.map((t) => (
                <option key={t} value={t}>
                  {t}
                </option>
              ))}
            </select>
          </div>

          <button
            type="submit"
            className="btn-primary btn-full-width"
            disabled={isLoading || !prompt.trim()}
          >
            {isLoading ? (
              <>
                <Loader2 size={16} className="spinner" />
                <span>Generating copy...</span>
              </>
            ) : (
              <>
                <Sparkles size={16} />
                <span>Generate Caption</span>
              </>
            )}
          </button>
        </form>

        {error && (
          <div className="error-banner mt-3">
            <AlertCircle size={15} />
            <span>{error}</span>
          </div>
        )}

        {generatedCaption && (
          <div className="generated-result-box mt-3">
            <div className="result-header">
              <span className="result-label">Generated Output</span>
              <span className="char-count">{generatedCaption.length} chars</span>
            </div>
            <p className="result-content">{generatedCaption}</p>
            <div className="result-actions">
              <button type="button" className="btn-secondary btn-sm" onClick={handleCopy}>
                {copied ? <Check size={14} /> : <Copy size={14} />}
                <span>{copied ? 'Copied' : 'Copy'}</span>
              </button>
              <button type="button" className="btn-primary btn-sm" onClick={handleApply}>
                <Send size={14} />
                <span>Insert in Composer</span>
              </button>
            </div>
          </div>
        )}
      </div>
    </Modal>
  );
}
