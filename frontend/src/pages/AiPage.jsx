import { useState } from 'react';
import {
  Sparkles,
  Copy,
  Check,
  Send,
  AlertCircle,
  Loader2,
} from 'lucide-react';
import { aiApi } from '../api/aiApi';

export function AiPage({ onUseInPost }) {
  const [prompt, setPrompt] = useState('');
  const [tone, setTone] = useState('Professional');
  const [includeHashtags, setIncludeHashtags] = useState(true);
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
      const fullPrompt = includeHashtags
        ? `${prompt.trim()} (include relevant hashtags)`
        : prompt.trim();
      const response = await aiApi.generateCaption(fullPrompt, tone);
      if (response && response.caption) {
        setGeneratedCaption(response.caption);
      } else {
        throw new Error('No caption returned from AI generator.');
      }
    } catch (err) {
      setError(
        err.message ||
          'Failed to generate caption. Ensure GEMINI_API_KEY is configured in backend environment.'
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

  return (
    <div className="page-content">
      <div className="page-header-row">
        <div>
          <h2 className="page-heading">Gemini AI Copywriter</h2>
          <p className="page-subheading">
            Generate high-converting, platform-tailored social copy with Google Gemini AI
          </p>
        </div>
      </div>

      <div className="ai-workbench-grid">
        {/* Left Column: Form Controls */}
        <div className="ai-control-panel">
          <form onSubmit={handleGenerate} className="ai-form">
            <div className="form-group">
              <label htmlFor="aiPrompt" className="form-label">
                What is your post about?
              </label>
              <textarea
                id="aiPrompt"
                className="form-textarea"
                rows={4}
                placeholder="e.g. Announcing our new open-source developer tool for automated social scheduling..."
                value={prompt}
                onChange={(e) => setPrompt(e.target.value)}
                required
              />
            </div>

            <div className="form-group">
              <label className="form-label">Voice & Tone</label>
              <div className="tone-pill-group">
                {tones.map((t) => (
                  <button
                    key={t}
                    type="button"
                    className={`tone-pill ${tone === t ? 'active' : ''}`}
                    onClick={() => setTone(t)}
                  >
                    {t}
                  </button>
                ))}
              </div>
            </div>

            <div className="form-checkbox-row">
              <input
                id="hashtags"
                type="checkbox"
                checked={includeHashtags}
                onChange={(e) => setIncludeHashtags(e.target.checked)}
              />
              <label htmlFor="hashtags" className="checkbox-label">
                Include relevant hashtags
              </label>
            </div>

            <button
              type="submit"
              className="btn-primary btn-full-width"
              disabled={isLoading || !prompt.trim()}
            >
              {isLoading ? (
                <>
                  <Loader2 size={16} className="spinner" />
                  <span>Synthesizing Copy...</span>
                </>
              ) : (
                <>
                  <Sparkles size={16} />
                  <span>Generate with Gemini</span>
                </>
              )}
            </button>
          </form>

          {error && (
            <div className="error-banner mt-4">
              <AlertCircle size={16} />
              <span>{error}</span>
            </div>
          )}
        </div>

        {/* Right Column: Generated Output Preview */}
        <div className="ai-output-panel">
          <div className="output-panel-header">
            <span className="output-label">Generated Result</span>
            {generatedCaption && (
              <span className="char-count">{generatedCaption.length} characters</span>
            )}
          </div>

          <div className="output-panel-body">
            {generatedCaption ? (
              <div className="caption-preview-box">
                <p className="caption-text">{generatedCaption}</p>
              </div>
            ) : (
              <div className="output-placeholder">
                <Sparkles size={32} className="placeholder-icon" />
                <p>Your generated caption will appear here.</p>
                <span className="placeholder-hint">
                  Powered by Gemini AI with voice and tone constraints.
                </span>
              </div>
            )}
          </div>

          {generatedCaption && (
            <div className="output-panel-footer">
              <button className="btn-secondary" onClick={handleCopy}>
                {copied ? <Check size={16} /> : <Copy size={16} />}
                <span>{copied ? 'Copied!' : 'Copy to Clipboard'}</span>
              </button>

              {onUseInPost && (
                <button
                  className="btn-primary"
                  onClick={() => onUseInPost(generatedCaption)}
                >
                  <Send size={16} />
                  <span>Use in Post Composer</span>
                </button>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
