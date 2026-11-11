import { api } from './client';

export const socialApi = {
  getAccounts: () => api.get('/social/accounts'),
  getConnectUrl: (platform) => api.get(`/social/connect/${platform}`),
  syncAccounts: () => api.post('/social/sync'),
  disconnectAccount: (id) => api.delete(`/social/accounts/${id}`),
};
