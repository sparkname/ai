
import { reactive, readonly } from 'vue';
import { api } from './api';

interface User {
    id: number;
    username: string;
    email?: string;
    nickname?: string;
    avatarUrl?: string;
    createdAt?: string;
}

interface AuthState {
    token: string | null;
    user: User | null;
    isAuthenticated: boolean;
}

const state = reactive<AuthState>({
    token: localStorage.getItem('jwt_token'),
    user: null, // We'll fetch this on init if token exists
    isAuthenticated: !!localStorage.getItem('jwt_token'),
});

export const auth = {
    state: readonly(state),

    async login(username: string, password: string) {
        const data = await api.login(username, password);
        state.token = data.token;
        state.user = data.user;  // Use the full user object from API response
        state.isAuthenticated = true;
        localStorage.setItem('jwt_token', data.token);
    },

    async register(username: string, password: string, email?: string) {
        const data = await api.register(username, password, email);
        // 注册成功后自动登录
        state.token = data.token;
        state.user = data.user;
        state.isAuthenticated = true;
        localStorage.setItem('jwt_token', data.token);
    },

    logout() {
        state.token = null;
        state.user = null;
        state.isAuthenticated = false;
        localStorage.removeItem('jwt_token');
    },

    getToken() {
        return state.token;
    },

    // Initialize auth state (e.g. check if token is valid)
    async init() {
        if (state.token) {
            try {
                const user = await api.getMe(state.token);
                state.user = user;
            } catch (e) {
                console.error("Token invalid or expired", e);
                this.logout();
            }
        }
    }
};
