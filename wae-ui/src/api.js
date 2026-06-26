import axios from 'axios';

const api = axios.create({ baseURL: 'http://localhost:8080' });

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  (res) => res,
  (err) => {
    if (err.response?.status === 401) {
      localStorage.removeItem('token');
      window.location.href = '/login';
    }
    return Promise.reject(err);
  }
);

export const authApi = {
  signup: (data) => api.post('/auth/signup', data),
  login: (data) => api.post('/auth/login', data),
};

export const workflowApi = {
  create: (data) => api.post('/workflow', data),
  list: (page = 0) => api.get(`/workflow?page=${page}&size=10`),
  getById: (id) => api.get(`/workflow/${id}`),
  getDetail: (id) => api.get(`/workflow/${id}/detail`),
  getResult: (id) => api.get(`/workflow/${id}/result`),
  execute: (id) => api.post(`/workflow/${id}/execute`),
  retry: (id) => api.post(`/workflow/${id}/retry`),
  upload: (id, file) => {
    const formData = new FormData();
    formData.append('file', file);
    return api.post(`/workflow/${id}/upload`, formData, { headers: { 'Content-Type': 'multipart/form-data' } });
  },
  downloadUrl: (id) => `http://localhost:8080/workflow/${id}/download`,
};

export const analyticsApi = {
  dashboard: () => api.get('/dashboard'),
};

export default api;
