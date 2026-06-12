import { createApp } from 'vue';
import { VueQueryPlugin, QueryClient } from '@tanstack/vue-query';
import App from './App.vue';
import router from './router';
import './styles/global.css';

const queryClient = new QueryClient();

createApp(App)
  .use(router)
  .use(VueQueryPlugin, { queryClient })
  .mount('#app');
