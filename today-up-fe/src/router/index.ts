import { createRouter, createWebHistory } from 'vue-router';
import MainPage from '../pages/MainPage.vue';
import ForecastPage from '../pages/ForecastPage.vue';
import AlertPage from '../pages/AlertPage.vue';
import LoginPage from '../pages/LoginPage.vue';
import RegisterPage from '../pages/RegisterPage.vue';
import ReportPage from '../pages/ReportPage.vue';
import MyPage from '../pages/MyPage.vue';
import NotFoundPage from '../pages/NotFoundPage.vue';
import TogetherListPage from '../pages/together/TogetherListPage.vue';
import TogetherCreatePage from '../pages/together/TogetherCreatePage.vue';
import TogetherSharePage from '../pages/together/TogetherSharePage.vue';
import TogetherPlanPage from '../pages/together/TogetherPlanPage.vue';
import { validateAccessToken } from '../utils/utils';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', component: MainPage },
    { path: '/forecast', component: ForecastPage },
    { path: '/alert', component: AlertPage },
    { path: '/login', component: LoginPage },
    { path: '/register', component: RegisterPage },
    { path: '/together', component: TogetherListPage, meta: { requiresLogin: true } },
    { path: '/together/new', component: TogetherCreatePage, meta: { requiresLogin: true } },
    // 여기부터는 링크를 받은 친구도 로그인 없이 연다.
    { path: '/together/:linkToken', component: TogetherPlanPage },
    { path: '/together/:linkToken/share', component: TogetherSharePage },
    { path: '/report', component: ReportPage },
    { path: '/myPage', component: MyPage },
    { path: '/:pathMatch(.*)*', component: NotFoundPage },
  ],
  scrollBehavior: (_to, _from, savedPosition) => savedPosition ?? { top: 0 },
});

router.beforeEach((to) => {
  if (!to.meta.requiresLogin || validateAccessToken()) return true;
  return { path: '/login', query: { redirect: to.fullPath } };
});

export default router;
