-- Recompensa diaria, regalos por tiempo jugado y ganancias sin conexión.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Recompensas = require(Shared.Recompensas)
local Remotos = require(Shared.Remotos)
local Mejoras = require(Shared.Mejoras)
local Recetas = require(Shared.Recetas)
local Tema = require(Shared.Tema)
local Formato = require(Shared.Formato)
local Datos = require(script.Parent.Datos)
local Economia = require(script.Parent.Economia)
local Insignias = require(script.Parent.Insignias)
local Misiones = require(script.Parent.Misiones)

local eventoEfecto = Remotos.evento("Efecto")

local Servicio = {}

local function reclamarDiario(jugador: Player): (boolean, string)
	local perfil = Datos.obtener(jugador)
	if not perfil then
		return false, "⏳ Cargando..."
	end
	local hoy = Recompensas.dia(os.time())
	if perfil.diario.ultimoDia == hoy then
		return false, "Ya reclamaste el regalo de hoy. ¡Vuelve mañana!"
	end
	-- La racha sigue si ayer también se reclamó; si no, vuelve a empezar.
	local racha = if perfil.diario.ultimoDia == hoy - 1 then perfil.diario.racha + 1 else 1
	perfil.diario.ultimoDia = hoy
	perfil.diario.racha = racha
	local indice = ((racha - 1) % #Recompensas.DIARIO) + 1
	local premio = math.floor(Recompensas.DIARIO[indice] * Datos.multiplicadorPueblo(perfil))
	Datos.sumarMonedas(jugador, premio)
	Insignias.revisar(jugador)
	return true, `📅 ¡Día {racha} de racha! +🪙 {Formato.numero(premio)}`
end

local function reclamarRegalo(jugador: Player, indice: number): (boolean, string)
	local perfil = Datos.obtener(jugador)
	local sesion = Datos.sesion(jugador)
	local regalo = Recompensas.REGALOS[indice]
	if not perfil or not sesion or not regalo then
		return false, "Regalo no válido"
	end
	-- Claves de texto: las tablas con números sueltos no viajan bien por la red.
	if sesion.regalos[tostring(indice)] then
		return false, "Ya abriste este regalo"
	end
	if os.time() - sesion.inicio < regalo.minutos * 60 then
		return false, "⏳ Aún no está listo"
	end
	sesion.regalos[tostring(indice)] = true
	local premio = math.floor(regalo.monedas * Datos.multiplicadorPueblo(perfil))
	Datos.sumarMonedas(jugador, premio)
	return true, `🎁 ¡Regalo abierto! +🪙 {Formato.numero(premio)}`
end

-- Si tienes el Ayudante Ñoqui, sigue vendiendo (más despacio) mientras no juegas.
local function gananciasDesconectado(jugador: Player, perfil: Datos.Perfil, segundos: number)
	local nivel = Economia.nivel(perfil, "ayudante")
	if nivel <= 0 or segundos < 120 then
		return
	end
	local horas = math.min(segundos / 3600, Recompensas.HORAS_MAX_DESCONECTADO)
	local platosPorMinuto = Mejoras.valor("ayudante", nivel)
	local platos = platosPorMinuto * horas * 60 * Recompensas.FACTOR_DESCONECTADO
	local precio = Recetas.pastas[1].precio * Datos.multiplicadorPueblo(perfil) * Mejoras.valor("gourmet", Economia.nivel(perfil, "gourmet"))
	local total = math.floor(platos * precio * Economia.bonoEstrellas(perfil))
	if total > 0 then
		Datos.sumarMonedas(jugador, total)
		task.delay(4, function()
			eventoEfecto:FireClient(jugador, {
				tipo = "logro",
				texto = `🤖 Mientras no estabas, el Ayudante Ñoqui ganó 🪙 {Formato.numero(total)}`,
				color = Tema.Colores.Turquesa,
			})
		end)
	end
end

function Servicio.iniciar()
	Remotos.funcion("Reclamar").OnServerInvoke = function(jugador, tipo, indice)
		local ok, mensaje
		if tipo == "diario" then
			ok, mensaje = reclamarDiario(jugador)
		elseif tipo == "regalo" and type(indice) == "number" then
			ok, mensaje = reclamarRegalo(jugador, math.floor(indice))
		elseif tipo == "mision" and type(indice) == "number" then
			ok, mensaje = Misiones.reclamar(jugador, math.floor(indice))
		else
			ok, mensaje = false, "No válido"
		end
		Datos.enviar(jugador)
		return ok, mensaje
	end
	Datos.Cargado:Connect(gananciasDesconectado)
end

return Servicio
