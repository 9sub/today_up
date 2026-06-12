import { createRouter, createWebHistory } from 'vue-router';
import MainPage from '../pages/MainPage.vue';
import ForecastPage from '../pages/ForecastPage.vue';
import AlertPage from '../pages/AlertPage.vue';
import LoginPage from '../pages/LoginPage.vue';
import RegisterPage from '../pages/RegisterPage.vue';
import ReportPage from '../pages/ReportPage.vue';
import MyPage from '../pages/MyPage.vue';
import NotFoundPage from '../pages/NotFoundPage.vue';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: MainPage },
    { path: '/forecast', component: ForecastPage },
    { path: '/alert', component: AlertPage },
    { path: '/login', component: LoginPage },
    { path: '/register', component: RegisterPage },
    { path: '/report', component: ReportPage },
    { path: '/myPage', component: MyPage },
    { path: '/:pathMatch(.*)*', component: NotFoundPage },
  ],
});

export default router;
