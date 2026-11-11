import { useState, useEffect, useRef } from 'react';
import {
  Sparkles,
  Calendar,
  Send,
  Save,
  Clock,
  AlertCircle,
  Loader2,
  Share2,
  Upload,
  Link as LinkIcon,
  Trash2,
} from 'lucide-react';
import { Modal } from './Modal';
import { postApi } from '../api/postApi';

export function CreatePostModal({
  isOpen,
  onClose,
  onPostCreated,
  onOpenAiModal,
  initialContent = '',
  initialPlatform = '',
}) {
  const [content, setContent] = useState('');
  const [mediaUrl, setMediaUrl] = useState('');
  const [mediaTab, setMediaTab] = useState('upload'); // 'upload' | 'url'
  const [selectedImageFile, setSelectedImageFile] = useState(null);
  const [imagePreview, setImagePreview] = useState('');
  const [isUploadingImage, setIsUploadingImage] = useState(false);
  const [mediaValidationWarning, setMediaValidationWarning] = useState(null);
  const fileInputRef = useRef(null);

  const [selectedPlatforms, setSelectedPlatforms] = useState(['TWITTER']);
  const [scheduleMode, setScheduleMode] = useState(false);
  const [scheduledAt, setScheduledAt] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState(null);

  const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
  const ALLOWED_EXTENSIONS = ['.jpg', '.jpeg', '.png', '.webp'];
  const MAX_SIZE_MB = 10;
  const MAX_SIZE_BYTES = MAX_SIZE_MB * 1024 * 1024;

  const availablePlatforms = [
    { id: 'TWITTER', label: 'X (Twitter)' },
    { id: 'LINKEDIN', label: 'LinkedIn' },
    { id: 'FACEBOOK', label: 'Facebook' },
    { id: 'INSTAGRAM', label: 'Instagram' },
  ];

  useEffect(() => {
    if (initialContent) {
      setContent(initialContent);
    }
  }, [initialContent]);

  useEffect(() => {
    if (initialPlatform) {
      setSelectedPlatforms([initialPlatform]);
    }
  }, [initialPlatform]);

  const togglePlatform = (id) => {
    setSelectedPlatforms((prev) =>
      prev.includes(id) ? prev.filter((p) => p !== id) : [...prev, id]
    );
  };

  const handleFileSelect = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;

    setMediaValidationWarning(null);

    const lowerName = file.name.toLowerCase();
    const hasValidExt = ALLOWED_EXTENSIONS.some((ext) => lowerName.endsWith(ext));
    const hasValidMime = ALLOWED_TYPES.includes(file.type.toLowerCase());

    if (!hasValidExt || (!hasValidMime && file.type)) {
      setMediaValidationWarning('Unsupported format. Please choose a JPG, PNG, or WEBP image.');
      if (fileInputRef.current) fileInputRef.current.value = '';
      return;
    }

    if (file.size > MAX_SIZE_BYTES) {
      setMediaValidationWarning(
        `File size (${(file.size / (1024 * 1024)).toFixed(1)}MB) exceeds the ${MAX_SIZE_MB}MB limit.`
      );
      if (fileInputRef.current) fileInputRef.current.value = '';
      return;
    }

    const objectUrl = URL.createObjectURL(file);
    setImagePreview(objectUrl);
    setSelectedImageFile(file);
    setIsUploadingImage(true);

    try {
      const uploadRes = await postApi.uploadImage(file);
      if (uploadRes && uploadRes.url) {
        setMediaUrl(uploadRes.url);
      } else {
        throw new Error('Upload succeeded but server did not return a media URL.');
      }
    } catch (uploadErr) {
      setMediaValidationWarning(
        uploadErr.message || 'Image upload failed. You can retry or enter a media URL.'
      );
      setImagePreview('');
      setSelectedImageFile(null);
      setMediaUrl('');
    } finally {
      setIsUploadingImage(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  const handleRemoveImage = () => {
    if (imagePreview && imagePreview.startsWith('blob:')) {
      URL.revokeObjectURL(imagePreview);
    }
    setImagePreview('');
    setSelectedImageFile(null);
    setMediaUrl('');
    setMediaValidationWarning(null);
    if (fileInputRef.current) fileInputRef.current.value = '';
  };

  const handleManualUrlChange = (url) => {
    setMediaUrl(url);
    setMediaValidationWarning(null);
    if (url.trim()) {
      setImagePreview(url.trim());
    } else {
      setImagePreview('');
    }
  };

  const resetForm = () => {
    setContent('');
    setMediaUrl('');
    setImagePreview('');
    setSelectedImageFile(null);
    setIsUploadingImage(false);
    setMediaValidationWarning(null);
    setScheduleMode(false);
    setScheduledAt('');
    setError(null);
    if (fileInputRef.current) fileInputRef.current.value = '';
  };

  const handleClose = () => {
    resetForm();
    onClose();
  };

  const handleSave = async (targetStatus) => {
    if (isUploadingImage) {
      setError('Please wait for the image upload to complete.');
      return;
    }

    const trimmedContent = content.trim();
    const trimmedMedia = mediaUrl.trim();

    if (!trimmedContent && !trimmedMedia) {
      setError('Please enter text content or attach an image.');
      return;
    }

    if (selectedPlatforms.includes('INSTAGRAM') && !trimmedMedia) {
      setError('Instagram requires an image attachment. Text-only posts are not supported on Instagram.');
      return;
    }

    if (targetStatus === 'SCHEDULED' && !scheduledAt) {
      setError('Please select a scheduled date and time.');
      return;
    }

    setIsSubmitting(true);
    setError(null);

    const postPayload = {
      content: trimmedContent,
      mediaUrl: trimmedMedia || null,
      targetPlatforms: selectedPlatforms.join(','),
      status: targetStatus === 'PUBLISH_NOW' ? 'DRAFT' : targetStatus,
      scheduledAt: targetStatus === 'SCHEDULED' ? new Date(scheduledAt).toISOString() : null,
    };

    try {
      const created = await postApi.createPost(postPayload);
      if (targetStatus === 'PUBLISH_NOW') {
        await postApi.publishNow(created.id);
      }
      resetForm();
      onPostCreated();
      onClose();
    } catch (err) {
      setError(err.message || 'Failed to process post. Please try again.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <Modal isOpen={isOpen} onClose={handleClose} title="Create Social Post">
      <div className="composer-container">
        {error && (
          <div className="error-banner mb-3">
            <AlertCircle size={16} />
            <span>{error}</span>
          </div>
        )}

        {/* Platform Selection */}
        <div className="composer-platforms">
          <label className="composer-section-label">Target Channels</label>
          <div className="platform-selector-row">
            {availablePlatforms.map((plat) => {
              const isSelected = selectedPlatforms.includes(plat.id);
              return (
                <button
                  key={plat.id}
                  type="button"
                  className={`platform-toggle-btn ${isSelected ? 'active' : ''}`}
                  onClick={() => togglePlatform(plat.id)}
                >
                  <Share2 size={13} />
                  <span>{plat.label}</span>
                </button>
              );
            })}
          </div>
        </div>

        {/* Content Input Area */}
        <div className="form-group">
          <div className="composer-label-row">
            <label htmlFor="postContent" className="composer-section-label">
              Post Content
            </label>
            <button
              type="button"
              className="ai-assist-link-btn"
              onClick={() => {
                onClose();
                onOpenAiModal();
              }}
            >
              <Sparkles size={14} />
              <span>Generate with Gemini</span>
            </button>
          </div>
          <textarea
            id="postContent"
            rows={4}
            className="form-textarea composer-textarea"
            placeholder="What's happening? Share thoughts, industry updates, or announcements..."
            value={content}
            onChange={(e) => setContent(e.target.value)}
          />
          <div className="composer-char-count">
            <span>{content.length} characters</span>
            {selectedPlatforms.includes('TWITTER') && content.length > 280 && (
              <span className="char-warning">Exceeds 280 chars for X</span>
            )}
          </div>
        </div>

        {/* Direct Image Upload / Media Section */}
        <div className="composer-media-section">
          <div className="media-section-header">
            <label className="composer-section-label">Media Attachment</label>
            <div className="media-source-tabs">
              <button
                type="button"
                className={`media-tab-btn ${mediaTab === 'upload' ? 'active' : ''}`}
                onClick={() => setMediaTab('upload')}
              >
                <Upload size={13} />
                <span>Upload Image</span>
              </button>
              <button
                type="button"
                className={`media-tab-btn ${mediaTab === 'url' ? 'active' : ''}`}
                onClick={() => setMediaTab('url')}
              >
                <LinkIcon size={13} />
                <span>Image URL</span>
              </button>
            </div>
          </div>

          {mediaValidationWarning && (
            <div className="media-validation-alert">
              <AlertCircle size={14} />
              <span>{mediaValidationWarning}</span>
            </div>
          )}

          {imagePreview ? (
            <div className="media-preview-container">
              <div className="media-preview-thumb-box">
                <img
                  src={imagePreview}
                  alt="Preview attachment"
                  className="media-preview-img"
                  onError={() => {
                    if (mediaTab === 'url') {
                      setMediaValidationWarning('Unable to load image from the provided URL.');
                    }
                  }}
                />
                {isUploadingImage && (
                  <div className="media-uploading-overlay">
                    <Loader2 size={18} className="spinner" />
                    <span>Uploading...</span>
                  </div>
                )}
              </div>
              <div className="media-preview-details">
                <span className="media-file-name">
                  {selectedImageFile ? selectedImageFile.name : (mediaUrl || 'Attached Media')}
                </span>
                {selectedImageFile && (
                  <span className="media-file-size">
                    {(selectedImageFile.size / (1024 * 1024)).toFixed(2)} MB • {selectedImageFile.type.replace('image/', '').toUpperCase()}
                  </span>
                )}
                {mediaUrl && !selectedImageFile && (
                  <span className="media-file-size">Direct Media Link</span>
                )}
                <div className="media-preview-actions">
                  {mediaTab === 'upload' && (
                    <button
                      type="button"
                      className="btn-ghost btn-sm media-action-btn"
                      onClick={() => fileInputRef.current?.click()}
                      disabled={isUploadingImage}
                    >
                      <Upload size={13} />
                      <span>Replace</span>
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn-ghost btn-sm media-action-btn text-danger"
                    onClick={handleRemoveImage}
                    disabled={isUploadingImage}
                  >
                    <Trash2 size={13} />
                    <span>Remove</span>
                  </button>
                </div>
              </div>
            </div>
          ) : mediaTab === 'upload' ? (
            <div
              className="media-dropzone"
              onClick={() => fileInputRef.current?.click()}
              onKeyDown={(e) => (e.key === 'Enter' || e.key === ' ') && fileInputRef.current?.click()}
              role="button"
              tabIndex={0}
            >
              <input
                ref={fileInputRef}
                type="file"
                accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp"
                style={{ display: 'none' }}
                onChange={handleFileSelect}
              />
              <div className="dropzone-content">
                <div className="dropzone-icon-circle">
                  <Upload size={18} />
                </div>
                <div className="dropzone-text-group">
                  <span className="dropzone-primary-text">Click to select and upload an image</span>
                  <span className="dropzone-secondary-text">Supports JPG, PNG, WEBP (up to 10MB)</span>
                </div>
              </div>
            </div>
          ) : (
            <div className="media-url-input-box">
              <input
                id="mediaUrl"
                type="url"
                className="form-input"
                placeholder="https://images.example.com/banner.png"
                value={mediaUrl}
                onChange={(e) => handleManualUrlChange(e.target.value)}
              />
              <span className="media-input-hint">Direct link to an externally hosted image</span>
            </div>
          )}
        </div>

        {/* Schedule Mode Switch */}
        <div className="schedule-toggle-section">
          <button
            type="button"
            className={`btn-ghost schedule-switch-btn ${scheduleMode ? 'active' : ''}`}
            onClick={() => setScheduleMode(!scheduleMode)}
          >
            <Clock size={16} />
            <span>{scheduleMode ? 'Scheduling Enabled' : 'Schedule for Later'}</span>
          </button>

          {scheduleMode && (
            <div className="schedule-datetime-box">
              <label htmlFor="scheduleInput" className="form-label">
                Publish Date & Time
              </label>
              <input
                id="scheduleInput"
                type="datetime-local"
                className="form-input"
                value={scheduledAt}
                onChange={(e) => setScheduledAt(e.target.value)}
              />
            </div>
          )}
        </div>

        {/* Actions Footer */}
        <div className="composer-footer">
          <button
            type="button"
            className="btn-secondary"
            onClick={() => handleSave('DRAFT')}
            disabled={isSubmitting || isUploadingImage}
          >
            <Save size={16} />
            <span>Save Draft</span>
          </button>

          {scheduleMode ? (
            <button
              type="button"
              className="btn-primary"
              onClick={() => handleSave('SCHEDULED')}
              disabled={isSubmitting || !scheduledAt || isUploadingImage}
            >
              {isSubmitting ? (
                <>
                  <Loader2 size={16} className="spinner" />
                  <span>Scheduling...</span>
                </>
              ) : (
                <>
                  <Calendar size={16} />
                  <span>Confirm Schedule</span>
                </>
              )}
            </button>
          ) : (
            <button
              type="button"
              className="btn-primary"
              onClick={() => handleSave('PUBLISH_NOW')}
              disabled={isSubmitting || isUploadingImage}
            >
              {isSubmitting ? (
                <>
                  <Loader2 size={16} className="spinner" />
                  <span>Publishing...</span>
                </>
              ) : (
                <>
                  <Send size={16} />
                  <span>Publish Now</span>
                </>
              )}
            </button>
          )}
        </div>
      </div>
    </Modal>
  );
}
