import { defineStore } from 'pinia'
import { getDictData } from '@/api/system/dict'

// 用模块级 Map 做请求合并：同一字典被多个组件同时请求时只发一次网络请求（Map 不需要响应式）
const inflight = new Map()

export const useDictStore = defineStore('dict', {
  state: () => ({
    // { [typeCode]: [{ code, name, value }] }
    dicts: {}
  }),
  actions: {
    /**
     * 获取字典项（带缓存）。force=true 时强制绕过缓存重新拉取。
     */
    getDict(typeCode, force = false) {
      if (!typeCode) return Promise.resolve([])
      if (!force && Array.isArray(this.dicts[typeCode])) return Promise.resolve(this.dicts[typeCode])
      if (!force && inflight.has(typeCode)) return inflight.get(typeCode)

      const promise = getDictData(typeCode)
        .then((data) => {
          const list = Array.isArray(data) ? data : []
          this.dicts[typeCode] = list
          return list
        })
        .finally(() => {
          inflight.delete(typeCode)
        })
      inflight.set(typeCode, promise)
      return promise
    },
    refreshDict(typeCode) {
      return this.getDict(typeCode, true)
    },
    getCached(typeCode) {
      return Array.isArray(this.dicts[typeCode]) ? this.dicts[typeCode] : []
    },
    /** 字典被修改后清理前端缓存；不传参数则清空全部 */
    clearDictCache(typeCode) {
      if (typeCode) delete this.dicts[typeCode]
      else this.dicts = {}
    }
  }
})
