
interface User {
    id: number;
    username: string;
    email?: string;
    nickname?: string;
    avatarUrl?: string;
    createdAt?: string;
}

interface Evaluation {
    id: number;
    recordId: number;
    overallScore: number;
    strengths: string;
    weaknesses: string;
    suggestions: string;
    detailedFeedback: string;
    createdAt: string;
}

interface LoginResponse {
    token: string;
    message: string;
    user: User;
}

const API_BASE_URL = '/api';

export const api = {
    async login(username: string, password: string): Promise<LoginResponse> {
        console.log('API: Attempting login for', username);
        const response = await fetch(`${API_BASE_URL}/auth/login`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username, password }),
        });
        console.log('API: Login response status', response.status);
        if (!response.ok) {
            const errorData = await response.json().catch(() => ({}));
            console.error('API: Login error', errorData);
            throw new Error(errorData.error || errorData.message || '登录失败');
        }
        const data = await response.json();
        console.log('API: Login success, data:', data);
        return data;
    },

    async register(username: string, password: string, email?: string): Promise<LoginResponse> {
        console.log('API: Attempting register for', username);
        const response = await fetch(`${API_BASE_URL}/auth/register`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username, password, email: email?.trim() ? email.trim() : undefined }),
        });
        console.log('API: Register response status', response.status);
        if (!response.ok) {
            const errorData = await response.json().catch(() => ({}));
            console.error('API: Register error', errorData);
            throw new Error(errorData.error || errorData.message || '注册失败');
        }
        const data = await response.json();
        console.log('API: Register success, data:', data);
        return data;
    },

    async getMe(token: string): Promise<User> {
        const response = await fetch(`${API_BASE_URL}/auth/me`, {
            headers: { 'Authorization': `Bearer ${token}` },
        });
        if (!response.ok) throw new Error('Failed to fetch user');
        return response.json();
    },

    async getEvaluations(token: string): Promise<Evaluation[]> {
        const response = await fetch(`${API_BASE_URL}/evaluations/my`, {
            headers: { 'Authorization': `Bearer ${token}` },
        });
        if (!response.ok) throw new Error('Failed to fetch evaluations');
        return response.json();
    },

    async getMyInterviews(token: string): Promise<any[]> {
        const response = await fetch(`${API_BASE_URL}/interviews/my`, {
            headers: { 'Authorization': `Bearer ${token}` },
        });
        if (!response.ok) throw new Error('获取面试记录失败');
        return response.json();
    },

    async getInterview(recordId: number, token: string): Promise<any> {
        const response = await fetch(`${API_BASE_URL}/interviews/${recordId}`, {
            headers: { 'Authorization': `Bearer ${token}` },
        });
        if (!response.ok) throw new Error('获取面试详情失败');
        return response.json();
    },

    async getEvaluation(recordId: number, token: string): Promise<Evaluation> {
        const response = await fetch(`${API_BASE_URL}/evaluations/${recordId}`, {
            headers: { 'Authorization': `Bearer ${token}` },
        });
        if (!response.ok) throw new Error('Failed to fetch evaluation');
        return response.json();
    },

    async generateEvaluation(recordId: number, token: string): Promise<{ pending: boolean; evaluation?: Evaluation }> {
        const response = await fetch(`${API_BASE_URL}/evaluations/generate/${recordId}`, {
            method: 'POST',
            headers: { 'Authorization': `Bearer ${token}` },
        });
        if (response.status === 202) {
            return { pending: true };
        }
        if (!response.ok) {
            const errorData = await response.json().catch(() => ({}));
            throw new Error(errorData.error || '重新生成评估失败');
        }
        return { pending: false, evaluation: await response.json() };
    }
};
