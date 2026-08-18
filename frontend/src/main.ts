import { createPinia } from 'pinia'
import { createApp } from 'vue'

import App from './App.vue'
import { configureApplicationSession } from './appSession'
import './assets/main.css'
import router from './router'

const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
configureApplicationSession(pinia, router)
app.use(router)
app.mount('#app')
