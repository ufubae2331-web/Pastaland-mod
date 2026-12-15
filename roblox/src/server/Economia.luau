-- Precios, compras y el Renacer Estelar.
local ReplicatedStorage = game:GetService("ReplicatedStorage")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Config = require(Shared.Config)
local Recetas = require(Shared.Recetas)
local Mejoras = require(Shared.Mejoras)
local Pueblos = require(Shared.Pueblos)
local Cosmeticos = require(Shared.Cosmeticos)
local Mascotas = require(Shared.Mascotas)
local Remotos = require(Shared.Remotos)
local Datos = require(script.Parent.Datos)
local Insignias = require(script.Parent.Insignias)
local Personaje = require(script.Parent.Personaje)
local Analitica = require(script.Parent.Analitica)

local eventoEfecto = Remotos.evento("Efecto")

local Economia = {}

function Economia.nivel(perfil: Datos.Perfil?, id: string): number
	if not perfil then
		return 0
	end
	return perfil.mejoras[id] or 0
end

-- Estrellas del renacer y mascotas equipadas: se aplican a todo lo que se gana jugando.
function Economia.bonoEstrellas(perfil: Datos.Perfil): number
	return (1 + Config.BONO_ESTRELLA * perfil.estrellas) * (1 + Mascotas.bonoTotal(perfil.mascotasEquipadas))
end

-- Monedas que gana UN jugador por un plato, con sus propias mejoras.
function Economia.valorPlato(
	perfil: Datos.Perfil,
	pastaId: string,
	salsaId: string,
	puebloId: string,
	recompensaDificultad: number,
	fraccionPaciencia: number, -- 1 = recién llegado, 0 = a punto de irse
	extra: number -- combo, masa fresca, etc.
): number
	local pasta = Recetas.pastaPorId[pastaId]
	local salsa = Recetas.salsaPorId[salsaId]
	local pueblo = Pueblos.porId[puebloId]
	if not pasta or not salsa or not pueblo then
		return 0
	end
	local base = pasta.precio * salsa.multiplicador * pueblo.multiplicador
	local gourmet = Mejoras.valor("gourmet", Economia.nivel(perfil, "gourmet"))
	local propina = 1 + Mejoras.valor("propinas", Economia.nivel(perfil, "propinas")) * math.clamp(fraccionPaciencia, 0, 1)
	return math.max(1, math.floor(base * gourmet * propina * recompensaDificultad * extra * Economia.bonoEstrellas(perfil)))
end

function Economia.monedaCamino(perfil: Datos.Perfil, puebloId: string): number
	local pueblo = Pueblos.porId[puebloId]
	local mult = if pueblo then pueblo.multiplicador else 1
	return math.max(1, math.floor(3 * mult * Economia.bonoEstrellas(perfil)))
end

function Economia.estrellasPorRenacer(perfil: Datos.Perfil): number
	if perfil.ganadoEsteRenacer < Config.RENACER_MINIMO then
		return 0
	end
	return math.floor(math.sqrt(perfil.ganadoEsteRenacer / Config.RENACER_MINIMO))
end

function Economia.comprar(jugador: Player, tipo: string, id: string): (boolean, string)
	local perfil = Datos.obtener(jugador)
	if not perfil then
		return false, "Tus datos aún se están cargando"
	end
	if type(tipo) ~= "string" or type(id) ~= "string" then
		return false, "Compra no válida"
	end

	if tipo == "mejora" then
		local mejora = Mejoras.porId[id]
		if not mejora then
			return false, "Esa mejora no existe"
		end
		local nivel = perfil.mejoras[id] or 0
		if mejora.maximo and nivel >= mejora.maximo then
			return false, "¡Ya está al máximo!"
		end
		local precio = Mejoras.coste(mejora, nivel)
		if not Datos.gastar(jugador, precio) then
			return false, "Te faltan monedas"
		end
		perfil.mejoras[id] = nivel + 1
		Analitica.monedas(jugador, false, precio, perfil.monedas, "Mejora", id)
		Analitica.paso(jugador, "mejora")
		Datos.enviar(jugador)
		return true, `{mejora.emoji} ¡{mejora.nombre} nivel {nivel + 1}!`
	elseif tipo == "receta" then
		local receta: any = Recetas.pastaPorId[id] or Recetas.salsaPorId[id] or Recetas.extraPorId[id]
		if not receta then
			return false, "Esa receta no existe"
		end
		if perfil.recetas[id] then
			return false, "Ya la tienes"
		end
		if not Datos.gastar(jugador, receta.coste) then
			return false, "Te faltan monedas"
		end
		perfil.recetas[id] = true
		Analitica.monedas(jugador, false, receta.coste, perfil.monedas, "Receta", id)
		Datos.enviar(jugador)
		return true, `{receta.emoji} ¡Nueva receta: {receta.nombre}!`
	elseif tipo == "pueblo" then
		local pueblo = Pueblos.porId[id]
		if not pueblo then
			return false, "Ese pueblo no existe"
		end
		if perfil.pueblos[id] then
			return false, "Ya lo tienes"
		end
		if not Datos.gastar(jugador, pueblo.coste) then
			return false, "Te faltan monedas"
		end
		perfil.pueblos[id] = true
		Analitica.monedas(jugador, false, pueblo.coste, perfil.monedas, "Pueblo", id)
		Datos.enviar(jugador)
		Insignias.revisar(jugador)
		return true, `{pueblo.emoji} ¡Nuevo destino: {pueblo.nombre}!`
	elseif tipo == "renacer" then
		local ganadas = Economia.estrellasPorRenacer(perfil)
		if ganadas <= 0 then
			return false, "Aún no puedes renacer"
		end
		local nuevo = Datos.plantilla()
		perfil.monedas = 0
		perfil.ganadoEsteRenacer = 0
		perfil.mejoras = nuevo.mejoras
		perfil.recetas = nuevo.recetas
		perfil.pueblos = nuevo.pueblos
		perfil.estrellas += ganadas
		perfil.renacimientos += 1
		Datos.enviar(jugador)
		Insignias.revisar(jugador)
		return true, `⭐ ¡Renaciste con {ganadas} estrellas nuevas!`
	elseif tipo == "pintura" or tipo == "gorro" then
		local item: any = if tipo == "pintura" then Cosmeticos.pinturaPorId[id] else Cosmeticos.gorroPorId[id]
		if not item then
			return false, "Eso no existe"
		end
		if not perfil.cosmeticos[id] then
			if item.pase then
				return false, "Se consigue con un pase de la tienda VIP"
			end
			if not Datos.gastar(jugador, item.coste) then
				return false, "Te faltan monedas"
			end
			perfil.cosmeticos[id] = true
		end
		perfil.equipado[tipo] = id
		Datos.enviar(jugador)
		Personaje.aplicar(jugador)
		return true, `{item.emoji} ¡{item.nombre} equipado!`
	elseif tipo == "huevo" then
		local precio = Mascotas.costeHuevo(perfil.huevosAbiertos)
		if not Datos.gastar(jugador, precio) then
			return false, "Te faltan monedas"
		end
		local mascota = Mascotas.sortear(math.random())
		perfil.huevosAbiertos += 1
		Analitica.monedas(jugador, false, precio, perfil.monedas, "Huevo", mascota.id)
		perfil.mascotas[mascota.id] = (perfil.mascotas[mascota.id] or 0) + 1
		-- La primera de cada tipo se equipa sola si hay hueco.
		if #perfil.mascotasEquipadas < Mascotas.MAX_EQUIPADAS and not table.find(perfil.mascotasEquipadas, mascota.id) then
			table.insert(perfil.mascotasEquipadas, mascota.id)
		end
		Datos.enviar(jugador)
		Personaje.aplicar(jugador)
		Insignias.revisar(jugador)
		eventoEfecto:FireClient(jugador, { tipo = "huevo", mascota = mascota.id })
		local rareza = Mascotas.rarezas[mascota.rareza]
		return true, `{mascota.emoji} ¡{mascota.nombre} ({rareza.nombre})!`
	elseif tipo == "equiparMascota" then
		if not Mascotas.porId[id] or (perfil.mascotas[id] or 0) <= 0 then
			return false, "No tienes esa mascota"
		end
		local i = table.find(perfil.mascotasEquipadas, id)
		if i then
			table.remove(perfil.mascotasEquipadas, i)
		else
			if #perfil.mascotasEquipadas >= Mascotas.MAX_EQUIPADAS then
				return false, `Solo puedes llevar {Mascotas.MAX_EQUIPADAS} mascotas`
			end
			table.insert(perfil.mascotasEquipadas, id)
		end
		Datos.enviar(jugador)
		Personaje.aplicar(jugador)
		return true, if i then "Mascota guardada" else `{Mascotas.porId[id].emoji} ¡Te acompaña!`
	end
	return false, "Compra no válida"
end

return Economia
