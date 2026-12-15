import {defineConfig} from 'vite'

export default defineConfig({
  server: {
    port: 5174,
    proxy: {
      '/api/v1/rewards/': process.env.REWARD_GATEWAY_URL || 'http://127.0.0.1:8080'
    }
  }
})
