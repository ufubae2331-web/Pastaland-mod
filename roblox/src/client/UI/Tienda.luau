-- Barra de monedas (siempre visible) y la tienda: mejoras, recetas, pueblos y renacer.
local ReplicatedStorage = game:GetService("ReplicatedStorage")
local MarketplaceService = game:GetService("MarketplaceService")
local Players = game:GetService("Players")

local Shared = ReplicatedStorage:WaitForChild("Shared")
local Tema = require(Shared.Tema)
local Config = require(Shared.Config)
local Remotos = require(Shared.Remotos)
local Mejoras = require(Shared.Mejoras)
local Recetas = require(Shared.Recetas)
local Pueblos = require(Shared.Pueblos)
local Formato = require(Shared.Formato)
local Cosmeticos = require(Shared.Cosmeticos)
local Mascotas = require(Shared.Mascotas)
local Logros = require(Shared.Logros)
local Kit = require(script.Parent.Kit)
local Efectos = require(script.Parent.Efectos)
local Estado = require(script.Parent.Parent.Estado)
local Sonidos = require(script.Parent.Parent.Sonidos)

local C = Tema.Colores
local Tienda = {}

local _, raiz = Kit.pantalla("Tienda", 20)
local pestana = "mejoras"
local confirmarRenacer = false

-- ===== Barra superior =====
local barra = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	AnchorPoint = Vector2.new(1, 0),
	Position = UDim2.new(1, -16, 0, 14),
	Size = UDim2.fromOffset(560, 56),
	Parent = raiz,
})
local disposicion = Kit.lista(barra, 10, true)
disposicion.HorizontalAlignment = Enum.HorizontalAlignment.Right

local function pastilla(color: Color3, orden: number): TextLabel
	local f = Kit.nuevo("Frame", {
		BackgroundColor3 = color,
		Size = UDim2.fromOffset(170, 52),
		LayoutOrder = orden,
		Parent = barra,
	})
	Kit.esquinas(f, 26)
	Kit.borde(f, 4)
	Kit.degradado(f, Color3.new(1, 1, 1), Color3.fromRGB(215, 215, 215))
	local t = Kit.texto({ Size = UDim2.fromScale(1, 1), Parent = f })
	Kit.margen(f, 8)
	return t
end
local textoMonedas = pastilla(C.Amarillo, 1)
local textoEstrellas = pastilla(C.Morado, 2)
textoEstrellas.Parent.Size = UDim2.fromOffset(110, 52)

local panel: Frame
local botonTienda = Kit.boton("🛒 TIENDA", C.Rosa, function()
	panel.Visible = not panel.Visible
	if panel.Visible then
		Kit.pop(panel, 0.7)
		Tienda.dibujar()
	end
end, { Size = UDim2.fromOffset(170, 52), LayoutOrder = 3, Parent = barra })
Kit.latido(botonTienda)

-- ===== Panel =====
panel = Kit.panel({
	AnchorPoint = Vector2.new(0.5, 0.5),
	Position = UDim2.fromScale(0.5, 0.53),
	Size = UDim2.fromOffset(960, 580),
	Visible = false,
	ZIndex = 5,
	Parent = raiz,
})
Kit.texto({
	Text = "🛒 Tienda del Chef",
	TextColor3 = C.Rosa,
	Position = UDim2.fromOffset(24, 12),
	Size = UDim2.fromOffset(420, 56),
	TextXAlignment = Enum.TextXAlignment.Left,
	Parent = panel,
})
Kit.boton("✖", C.Rojo, function()
	panel.Visible = false
end, { AnchorPoint = Vector2.new(1, 0), Position = UDim2.new(1, -16, 0, 14), Size = UDim2.fromOffset(54, 54), Parent = panel })

local filaPestanas = Kit.nuevo("Frame", {
	BackgroundTransparency = 1,
	Position = UDim2.fromOffset(24, 78),
	Size = UDim2.new(1, -48, 0, 52),
	Parent = panel,
})
Kit.lista(filaPestanas, 10, true)
local PESTANAS = {
	{ id = "mejoras", texto = "⚡ Mejoras", color = C.Naranja },
	{ id = "recetas", texto = "📖 Recetas", color = C.Verde },
	{ id = "pueblos", texto = "🗺️ Pueblos", color = C.Azul },
	{ id = "mascotas", texto = "🥚 Mascotas", color = C.Rosa },
	{ id = "estilo", texto = "🎨 Estilo", color = C.Turquesa },
	{ id = "logros", texto = "🏆 Logros", color = C.Amarillo },
	{ id = "renacer", texto = "⭐ Renacer", color = C.Morado },
	{ id = "vip", texto = "💎 VIP", color = C.Rojo },
}
local botonesPestana = {}
for i, p in PESTANAS do
	botonesPestana[p.id] = Kit.boton(p.texto, p.color, function()
		pestana = p.id
		confirmarRenacer = false
		Tienda.dibujar()
	end, { Size = UDim2.fromOffset(106, 50), LayoutOrder = i, Parent = filaPestanas })
end

local contenido = Kit.nuevo("ScrollingFrame", {
	BackgroundTransparency = 1,
	BorderSizePixel = 0,
	Position = UDim2.fromOffset(24, 144),
	Size = UDim2.new(1, -48, 1, -164),
	ScrollBarThickness = 10,
	ScrollBarImageColor3 = C.Rosa,
	AutomaticCanvasSize = Enum.AutomaticSize.Y,
	CanvasSize = UDim2.new(),
	Parent = panel,
})

local function comprar(tipo: string, id: string)
	local ok, mensaje = Remotos.funcion("Comprar"):InvokeServer(tipo, id)
	Efectos.aviso(mensaje, if ok then C.Verde else C.Rojo)
	if ok then
		Sonidos.tocar("compra")
		if tipo ~= "huevo" and tipo ~= "equiparMascota" then
			Efectos.confeti()
		end
	end
end

local function tarjeta(orden: number, emoji: string, titulo: string, linea1: string, linea2: string, color: Color3): Frame
	local t = Kit.nuevo("Frame", {
		BackgroundColor3 = C.Blanco,
		LayoutOrder = orden,
		Parent = contenido,
	})
	Kit.esquinas(t, 20)
	Kit.borde(t, 4, color)
	Kit.texto({ Text = emoji, Position = UDim2.fromOffset(10, 10), Size = UDim2.fromOffset(64, 64), ConBorde = false, Parent = t })
	Kit.texto({
		Text = titulo,
		TextColor3 = color,
		Position = UDim2.fromOffset(82, 10),
		Size = UDim2.new(1, -92, 0, 34),
		TextXAlignment = Enum.TextXAlignment.Left,
		Parent = t,
	})
	Kit.texto({
		Text = linea1,
		TextColor3 = C.Oscuro,
		ConBorde = false,
		Position = UDim2.fromOffset(82, 46),
		Size = UDim2.new(1, -92, 0, 22),
		TextXAlignment = Enum.TextXAlignment.Left,
		Parent = t,
	})
	Kit.texto({
		Text = linea2,
		TextColor3 = C.Gris,
		ConBorde = false,
		Position = UDim2.fromOffset(14, 82),
		Size = UDim2.new(1, -28, 0, 22),
		TextXAlignment = Enum.TextXAlignment.Left,
		Parent = t,
	})
	return t
end

local function botonCompra(t: Frame, texto: string, puede: boolean, alPulsar: (() -> ())?)
	Kit.boton(texto, if puede then C.Verde else C.Gris, if puede then alPulsar else nil, {
		AnchorPoint = Vector2.new(0.5, 1),
		Position = UDim2.new(0.5, 0, 1, -10),
		Size = UDim2.new(1, -28, 0, 46),
		Parent = t,
	})
end

function Tienda.dibujar()
	local datos = Estado.datos
	for id, b in botonesPestana do
		b.BackgroundTransparency = if id == pestana then 0 else 0.45
	end
	Kit.limpiar(contenido)
	for _, h in contenido:GetChildren() do
		if h:IsA("UIGridLayout") or h:IsA("UIListLayout") then
			h:Destroy()
		end
	end
	if not datos then
		Kit.texto({ Text = "⏳ Cargando...", Size = UDim2.new(1, 0, 0, 60), Parent = contenido })
		return
	end
	if pestana ~= "renacer" then
		Kit.nuevo("UIGridLayout", {
			CellSize = UDim2.fromOffset(282, 168),
			CellPadding = UDim2.fromOffset(14, 14),
			SortOrder = Enum.SortOrder.LayoutOrder,
			Parent = contenido,
		})
	end
	local monedas = datos.monedas

	if pestana == "mejoras" then
		for i, m in Mejoras.lista do
			local nivel = datos.mejoras[m.id] or 0
			local maximo = m.maximo and nivel >= m.maximo
			local linea = m.texto(m.valor(nivel))
			if not maximo then
				linea ..= "  →  " .. m.texto(m.valor(nivel + 1))
			end
			local t = tarjeta(i, m.emoji, `{m.nombre} · Nv {nivel}`, m.descripcion, linea, C.Naranja)
			if maximo then
				botonCompra(t, "🏆 ¡MÁXIMO!", false)
			else
				local precio = Mejoras.coste(m, nivel)
				botonCompra(t, "🪙 " .. Formato.numero(precio), monedas >= precio, function()
					comprar("mejora", m.id)
				end)
			end
		end
	elseif pestana == "recetas" then
		local orden = 0
		for _, p in Recetas.pastas do
			orden += 1
			local t = tarjeta(orden, p.emoji, p.nombre, "Pasta", `Precio base: 🪙 {p.precio}`, C.Naranja)
			if datos.recetas[p.id] then
				botonCompra(t, "✅ ¡La tienes!", false)
			else
				botonCompra(t, "🪙 " .. Formato.numero(p.coste), monedas >= p.coste, function()
					comprar("receta", p.id)
				end)
			end
		end
		for _, s in Recetas.salsas do
			orden += 1
			local t = tarjeta(orden, s.emoji, "Salsa " .. s.nombre, "Salsa", `Multiplica el plato ×{s.multiplicador}`, C.Rojo)
			if datos.recetas[s.id] then
				botonCompra(t, "✅ ¡La tienes!", false)
			else
				botonCompra(t, "🪙 " .. Formato.numero(s.coste), monedas >= s.coste, function()
					comprar("receta", s.id)
				end)
			end
		end
		for _, e in Recetas.extras do
			orden += 1
			local t = tarjeta(orden, e.emoji, e.nombre, "Extra (encima de la salsa)", `Si lo piden, paga ×{e.multiplicador}`, C.Morado)
			if datos.recetas[e.id] then
				botonCompra(t, "✅ ¡Lo tienes!", false)
			else
				botonCompra(t, "🪙 " .. Formato.numero(e.coste), monedas >= e.coste, function()
					comprar("receta", e.id)
				end)
			end
		end
	elseif pestana == "pueblos" then
		local sellos = 0
		for _, p in Pueblos.lista do
			if datos.sellos and datos.sellos[p.id] then
				sellos += 1
			end
		end
		tarjeta(0, "🗺️", "La Gran Gira", `Sellos: {sellos}/{#Pueblos.lista}`, "Consigue ⭐⭐⭐ en cada pueblo para su sello 🏅", C.Morado)
		for i, p in Pueblos.lista do
			local sello = if datos.sellos and datos.sellos[p.id] then " 🏅" else ""
			local t = tarjeta(i, p.emoji, p.nombre .. sello, "Nuevo destino", `Todo vale ×{p.multiplicador}`, C.Azul)
			if p.coste == 0 or datos.pueblos[p.id] then
				botonCompra(t, "✅ Desbloqueado", false)
			else
				botonCompra(t, "🪙 " .. Formato.numero(p.coste), monedas >= p.coste, function()
					comprar("pueblo", p.id)
				end)
			end
		end
	elseif pestana == "mascotas" then
		local precio = Mascotas.costeHuevo(datos.huevosAbiertos)
		local bono = Mascotas.bonoTotal(datos.mascotasEquipadas)
		local huevo = tarjeta(0, "🥚", "Huevo Sorpresa", "¡Puede salir un Unicornio!", `Llevas +{math.floor(bono * 100)}% monedas`, C.Rosa)
		botonCompra(huevo, "🪙 " .. Formato.numero(precio), monedas >= precio, function()
			comprar("huevo", "huevo")
		end)
		for i, m in Mascotas.lista do
			local cantidad = datos.mascotas[m.id] or 0
			local rareza = Mascotas.rarezas[m.rareza]
			local probabilidad = m.peso / Mascotas.pesoTotal * 100
			if cantidad > 0 then
				local puesta = table.find(datos.mascotasEquipadas, m.id) ~= nil
				local t = tarjeta(i, m.emoji, m.nombre, `{rareza.nombre} · +{math.floor(m.bono * 100)}% monedas`, `Tienes ×{cantidad}`, rareza.color)
				botonCompra(t, if puesta then "✅ Te acompaña" else "Llevar", true, function()
					comprar("equiparMascota", m.id)
				end)
			else
				local t = tarjeta(i, "❓", "???", `{rareza.nombre}`, string.format("Probabilidad: %.1f%%", probabilidad), rareza.color)
				botonCompra(t, "🔒 Sin descubrir", false)
			end
		end
	elseif pestana == "estilo" then
		local orden = 0
		for _, pintura in Cosmeticos.pinturas do
			orden += 1
			local t = tarjeta(orden, pintura.emoji, pintura.nombre, "Pintura de la autocaravana", "La que ve todo el grupo es la del anfitrión", pintura.principal)
			local tiene = datos.cosmeticos[pintura.id] == true
			if datos.equipado.pintura == pintura.id then
				botonCompra(t, "✅ Puesta", false)
			elseif tiene then
				botonCompra(t, "Poner", true, function()
					comprar("pintura", pintura.id)
				end)
			elseif pintura.pase then
				botonCompra(t, "💎 Pase VIP", false)
			else
				botonCompra(t, "🪙 " .. Formato.numero(pintura.coste), monedas >= pintura.coste, function()
					comprar("pintura", pintura.id)
				end)
			end
		end
		for _, gorro in Cosmeticos.gorros do
			orden += 1
			local t = tarjeta(orden, gorro.emoji, gorro.nombre, "Gorro para tu chef", "", gorro.color)
			if datos.equipado.gorro == gorro.id then
				botonCompra(t, "✅ Puesto", false)
			elseif datos.cosmeticos[gorro.id] then
				botonCompra(t, "Poner", true, function()
					comprar("gorro", gorro.id)
				end)
			else
				botonCompra(t, "🪙 " .. Formato.numero(gorro.coste), monedas >= gorro.coste, function()
					comprar("gorro", gorro.id)
				end)
			end
		end
	elseif pestana == "logros" then
		for i, l in Logros.lista do
			local hecho = datos.logros[l.id] == true
			local t = tarjeta(i, if hecho then l.emoji else "🔒", l.nombre, l.descripcion, "Premio: 🪙 " .. Formato.numero(l.premio), if hecho then C.Verde else C.Gris)
			botonCompra(t, if hecho then "✅ ¡Conseguido!" else "Sigue jugando", false)
		end
	elseif pestana == "vip" then
		local orden = 0
		local pases = datos.sesion and datos.sesion.pases or {}
		for nombre, pase in Config.PASES do
			if pase.id ~= 0 then
				orden += 1
				local t = tarjeta(orden, pase.emoji, pase.nombre, pase.descripcion, "Pase para siempre", C.Rojo)
				if pases[nombre] then
					botonCompra(t, "✅ ¡Lo tienes!", false)
				else
					botonCompra(t, "💎 Comprar", true, function()
						MarketplaceService:PromptGamePassPurchase(Players.LocalPlayer, pase.id)
					end)
				end
			end
		end
		for _, producto in Config.PRODUCTOS do
			if producto.id ~= 0 then
				orden += 1
				local t = tarjeta(orden, producto.emoji, producto.nombre, `Monedas de {producto.minutos} min de juego`, "Crece con tu mejor pueblo", C.Rojo)
				botonCompra(t, "💎 Comprar", true, function()
					MarketplaceService:PromptProductPurchase(Players.LocalPlayer, producto.id)
				end)
			end
		end
		if orden == 0 then
			local t = tarjeta(1, "🛠️", "Tienda VIP", "Aún no hay nada a la venta", "Pon los IDs en Config.luau", C.Gris)
			botonCompra(t, "Próximamente", false)
		end
	elseif pestana == "renacer" then
		Kit.lista(contenido, 12, false, true)
		local ganadas = 0
		if datos.ganadoEsteRenacer >= Config.RENACER_MINIMO then
			ganadas = math.floor(math.sqrt(datos.ganadoEsteRenacer / Config.RENACER_MINIMO))
		end
		Kit.texto({
			Text = "⭐ Renacer Estelar ⭐",
			TextColor3 = C.Morado,
			Size = UDim2.new(1, 0, 0, 56),
			LayoutOrder = 1,
			Parent = contenido,
		})
		Kit.texto({
			Text = "Empieza de nuevo (monedas, mejoras, recetas y pueblos) pero cada estrella te da "
				.. `+{math.floor(Config.BONO_ESTRELLA * 100)}% monedas para siempre.`,
			TextColor3 = C.Oscuro,
			ConBorde = false,
			TextWrapped = true,
			Size = UDim2.new(0.9, 0, 0, 70),
			LayoutOrder = 2,
			Parent = contenido,
		})
		Kit.texto({
			Text = `Tienes {datos.estrellas} ⭐ (×{string.format("%.1f", 1 + Config.BONO_ESTRELLA * datos.estrellas)} monedas)`,
			TextColor3 = C.Amarillo,
			Size = UDim2.new(1, 0, 0, 44),
			LayoutOrder = 3,
			Parent = contenido,
		})
		local progreso = math.clamp(datos.ganadoEsteRenacer / Config.RENACER_MINIMO, 0, 1)
		local carril = Kit.nuevo("Frame", {
			BackgroundColor3 = Color3.fromRGB(225, 215, 235),
			Size = UDim2.new(0.8, 0, 0, 30),
			LayoutOrder = 4,
			Parent = contenido,
		})
		Kit.esquinas(carril, 15)
		Kit.borde(carril, 3)
		local relleno = Kit.nuevo("Frame", { BackgroundColor3 = C.Morado, Size = UDim2.fromScale(progreso, 1), Parent = carril })
		Kit.esquinas(relleno, 15)
		Kit.texto({
			Text = `{Formato.numero(datos.ganadoEsteRenacer)} / {Formato.numero(Config.RENACER_MINIMO)} 🪙`,
			Size = UDim2.fromScale(1, 1),
			ZIndex = 2,
			Parent = carril,
		})
		if ganadas > 0 then
			Kit.boton(
				if confirmarRenacer then "¿Seguro? ¡Toca otra vez!" else `⭐ RENACER (+{ganadas} ⭐)`,
				if confirmarRenacer then C.Rojo else C.Morado,
				function()
					if confirmarRenacer then
						confirmarRenacer = false
						comprar("renacer", "renacer")
					else
						confirmarRenacer = true
						Tienda.dibujar()
					end
				end,
				{ Size = UDim2.fromOffset(420, 70), LayoutOrder = 5, Parent = contenido }
			)
		else
			Kit.texto({
				Text = "¡Sigue cocinando para poder renacer!",
				TextColor3 = C.Gris,
				ConBorde = false,
				Size = UDim2.new(1, 0, 0, 40),
				LayoutOrder = 5,
				Parent = contenido,
			})
		end
	end
end

function Tienda.iniciar()
	Estado.Cambio:Connect(function(clave)
		if clave ~= "datos" then
			return
		end
		local datos = Estado.datos
		textoMonedas.Text = "🪙 " .. Formato.numero(datos.monedas)
		textoEstrellas.Text = "⭐ " .. datos.estrellas
		if panel.Visible then
			Tienda.dibujar()
		end
	end)
	textoMonedas.Text = "🪙 ..."
	textoEstrellas.Text = "⭐ ..."
end

function Tienda.abrir()
	panel.Visible = true
	Kit.pop(panel, 0.7)
	Tienda.dibujar()
end

return Tienda
