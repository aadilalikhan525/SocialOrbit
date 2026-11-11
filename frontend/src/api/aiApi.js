import { api } from './client';

export const aiApi = {
  generateCaption: (prompt, tone = 'Professional', platform = null) =>
    api.post('/ai/generate', {
      prompt,
      tone,
      ...(platform ? { platform } : {}),
    }),
};
