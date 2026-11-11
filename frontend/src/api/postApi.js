import { api } from './client';

export const postApi = {
  getPosts: (status = '') => {
    const query = status ? `?status=${encodeURIComponent(status)}` : '';
    return api.get(`/posts${query}`);
  },
  createPost: (post) => api.post('/posts', post),
  updatePost: (id, post) => api.put(`/posts/${id}`, post),
  deletePost: (id) => api.delete(`/posts/${id}`),
  publishNow: (id) => api.post(`/posts/${id}/publish`, {}),
  syncPostStatus: (id) => api.post(`/posts/${id}/sync-status`, {}),
  uploadImage: (file) => {
    const formData = new FormData();
    formData.append('file', file);
    return api.upload('/media/upload', formData);
  },
};
